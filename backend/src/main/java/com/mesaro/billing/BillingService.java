package com.mesaro.billing;

import com.mesaro.billing.vat.BillingDocumentService;
import com.mesaro.billing.vat.OwnerTaxProfileRequest;
import com.mesaro.billing.vat.OwnerTaxProfileResponse;
import com.mesaro.billing.vat.StripeTaxInstruction;
import com.mesaro.billing.vat.VatProfileService;
import com.stripe.exception.StripeException;
import com.stripe.model.Charge;
import com.stripe.model.Customer;
import com.stripe.model.Invoice;
import com.stripe.model.Subscription;
import com.stripe.model.checkout.Session;
import com.mesaro.audit.AuditEventType;
import com.mesaro.audit.AuditService;
import com.mesaro.common.exception.ConflictException;
import com.mesaro.common.exception.ValidationException;
import com.mesaro.common.exception.BillingAccessBlockedException;
import com.mesaro.email.layout.BillingPaymentEmailComposer;
import com.mesaro.infra.EmailService;
import com.mesaro.outbox.OutboxService;
import com.mesaro.restaurant.Restaurant;
import com.mesaro.restaurant.RestaurantStatus;
import com.mesaro.security.RestaurantRole;
import com.mesaro.user.UserAccount;
import com.mesaro.user.UserAccountRepository;
import com.mesaro.user.UserRestaurant;
import com.mesaro.user.UserRestaurantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Business logic for owner-scoped subscription lifecycle.
 * One Stripe customer and one Stripe subscription per owner.
 * Subscription quantity controls owner restaurant quota.
 */
@Service
public class BillingService {

    private static final Logger log = LoggerFactory.getLogger(BillingService.class);
    private static final Set<String> BILLABLE_STRIPE_SUBSCRIPTION_STATUSES = Set.of(
            "active",
            "past_due",
            "unpaid",
            "paused",
            "trialing"
    );

    /** Full platform access while PAST_DUE until this elapses from {@code user_account.past_due_since}. */
    static final Duration PAST_DUE_GRACE_PERIOD = Duration.ofDays(7);

    private final StripeService stripeService;
    private final UserRestaurantRepository userRestaurantRepository;
    private final UserAccountRepository userAccountRepository;
    private final EmailService emailService;
    private final OutboxService outboxService;
    private final JdbcTemplate jdbcTemplate;
    private final AuditService auditService;
    private final VatProfileService vatProfileService;
    private final BillingDocumentService billingDocuments;

    public BillingService(StripeService stripeService,
                          UserRestaurantRepository userRestaurantRepository,
                          UserAccountRepository userAccountRepository,
                          EmailService emailService,
                          OutboxService outboxService,
                          JdbcTemplate jdbcTemplate,
                          AuditService auditService,
                          VatProfileService vatProfileService,
                          BillingDocumentService billingDocuments) {
        this.stripeService = stripeService;
        this.userRestaurantRepository = userRestaurantRepository;
        this.userAccountRepository = userAccountRepository;
        this.emailService = emailService;
        this.outboxService = outboxService;
        this.jdbcTemplate = jdbcTemplate;
        this.auditService = auditService;
        this.vatProfileService = vatProfileService;
        this.billingDocuments = billingDocuments;
    }

    // -------------------------------------------------------------------------
    // Access guard
    // -------------------------------------------------------------------------

    /**
     * Throws {@link BillingAccessBlockedException} (HTTP 402) if the owner's
     * billing status does not allow platform access.
     */
    @Transactional
    public void checkBillingAccess(Restaurant restaurant) {
        UserAccount owner = resolveOwnerForRestaurant(restaurant.getId());

        // Enforce owner trial expiry in real-time for guarded write operations.
        // Reconcile with Stripe first so a paid subscription is never locked out.
        cancelExpiredTrialIfUnpaid(owner, Instant.now());

        if (!ownerAllowsBillingAccess(owner, Instant.now())) {
            throw new BillingAccessBlockedException(
                    "Your subscription has expired. Please subscribe to continue.",
                    owner.getBillingStatus().name()
            );
        }
    }

    // -------------------------------------------------------------------------
    // Billing status query
    // -------------------------------------------------------------------------

    public BillingStatusResponse getBillingStatus(Restaurant restaurant) {
        UserAccount owner = resolveOwnerForRestaurant(restaurant.getId());
        reconcileOwnerFromStripe(owner);
        return buildBillingStatus(owner);
    }

    /**
     * Updates the owner subscription quantity in Stripe and synchronizes local quota.
     */
    @Transactional
    public BillingStatusResponse updateSubscriptionQuantity(Restaurant restaurant, int targetQuantity) {
        if (targetQuantity < 1) {
            throw new ValidationException("Quantity must be at least 1", "quantity");
        }

        UserAccount owner = resolveOwnerForRestaurant(restaurant.getId());
        long activeOwnedRestaurants = countActiveOwnedRestaurants(owner.getId());
        long minimumAllowedQuantity = Math.max(1L, activeOwnedRestaurants);
        if (targetQuantity < minimumAllowedQuantity) {
            throw new ConflictException(
                    "Cannot set quantity below active restaurants (" + activeOwnedRestaurants + "). "
                            + "Archive restaurants first.",
                    "quantity");
        }

        if (owner.getStripeSubscriptionId() == null || owner.getStripeSubscriptionId().isBlank()) {
            reconcileOwnerFromStripe(owner);
        }
        if (owner.getStripeSubscriptionId() == null || owner.getStripeSubscriptionId().isBlank()) {
            throw new ConflictException("No active subscription found. Start checkout first.");
        }

        try {
            Subscription subscription = stripeService.updateSubscriptionQuantity(
                    owner.getStripeSubscriptionId(), targetQuantity);
            owner.setStripeSubscriptionId(subscription.getId());
            SubscriptionStatus newStatus = mapStripeStatus(subscription.getStatus());
            owner.setBillingStatus(newStatus);
            if (newStatus != SubscriptionStatus.CANCELED) {
                owner.setBillingAccessUntil(null);
            }
            applyPastDueTimestampTransition(owner, newStatus, Instant.now());
            owner.setMaxRestaurants(Math.max(1, resolveSubscriptionQuantity(subscription)));
            if (owner.getBillingStatus() == SubscriptionStatus.ACTIVE && owner.getTrialEndsAt() != null) {
                owner.setTrialEndsAt(Instant.now());
            }
            userAccountRepository.save(owner);
            log.info("Owner {} subscription quantity updated to {}", owner.getId(), owner.getMaxRestaurants());
            return buildBillingStatus(owner);
        } catch (StripeException e) {
            throw new RuntimeException("Failed to update subscription quantity", e);
        }
    }

    // -------------------------------------------------------------------------
    // Checkout session creation (subscription sign-up)
    // -------------------------------------------------------------------------

    /**
     * Creates (or reuses) a Stripe Customer for the owner, then creates a
     * Checkout Session in subscription mode with quantity = active restaurant count.
     * <p>
     * Owners who already have a billable Stripe subscription must change capacity via
     * {@link #updateSubscriptionQuantity} — Checkout would create a second subscription.
     */
    @Transactional
    public String createCheckoutSession(Restaurant restaurant) {
        UserAccount owner = resolveOwnerForRestaurant(restaurant.getId());
        reconcileOwnerFromStripe(owner);
        if (hasBillableSubscription(owner)) {
            throw new ConflictException(
                    "An active subscription already exists. Increase restaurant capacity "
                            + "from Billing instead of starting a new checkout.",
                    "subscription");
        }
        try {
            StripeTaxInstruction tax = vatProfileService.requireForCheckout(owner);
            String customerId = ensureStripeCustomer(owner, restaurant, tax);
            long quantity = desiredSubscriptionQuantity(owner.getId());
            String idempotencyKey = "owner_checkout_" + owner.getId() + "_" + UUID.randomUUID();
            Session session = stripeService.createCheckoutSession(customerId, quantity, idempotencyKey, tax);
            log.info("Created owner checkout session {} for owner {} quantity={}",
                    session.getId(), owner.getId(), quantity);
            auditService.record(
                    AuditEventType.BILLING_CHECKOUT_STARTED,
                    restaurant.getId(),
                    owner.getId(),
                    owner.getId(),
                    "BILLING",
                    Map.of("quantity", quantity)
            );
            return session.getUrl();
        } catch (StripeException e) {
            log.error("Stripe error creating checkout session for owner {}: {}", owner.getId(), e.getMessage());
            throw new RuntimeException("Failed to create checkout session", e);
        }
    }

    // -------------------------------------------------------------------------
    // Customer Portal session
    // -------------------------------------------------------------------------

    /**
     * Creates a Stripe Billing Portal session for owner self-service management.
     */
    @Transactional
    public String createPortalSession(Restaurant restaurant) {
        UserAccount owner = resolveOwnerForRestaurant(restaurant.getId());
        if (owner.getStripeCustomerId() == null || owner.getStripeCustomerId().isBlank()) {
            throw new IllegalStateException("No Stripe customer found for owner " + owner.getId());
        }
        try {
            com.stripe.model.billingportal.Session session =
                    stripeService.createPortalSession(owner.getStripeCustomerId());
            log.info("Created Stripe portal session for owner {}", owner.getId());
            return session.getUrl();
        } catch (StripeException e) {
            log.error("Stripe error creating portal session for owner {}: {}", owner.getId(), e.getMessage());
            throw new RuntimeException("Failed to create portal session", e);
        }
    }

    // -------------------------------------------------------------------------
    // Trial expiry enforcement (scheduled)
    // -------------------------------------------------------------------------

    /**
     * Runs daily (configurable via {@code app.billing.expiry-check-cron}):
     * expires overdue owner trials and sends owner reminder emails.
     */
    @Scheduled(cron = "${app.billing.expiry-check-cron:0 0 6 * * *}")
    @Transactional
    public void enforceTrialExpiry() {
        Instant now = Instant.now();
        expireOverdueTrials(now);
        sendTrialEndingReminders(now);
    }

    private void expireOverdueTrials(Instant now) {
        List<UserAccount> expired = userAccountRepository
                .findByBillingStatusAndTrialEndsAtBefore(SubscriptionStatus.TRIALING, now);
        for (UserAccount owner : expired) {
            cancelExpiredTrialIfUnpaid(owner, now);
        }
        finalizeExpiredCancellationAccess(now);
    }

    /**
     * Sets TRIALING owners whose trial has ended to CANCELED only when Stripe has
     * no live paid subscription. A Stripe error on an already-linked subscription
     * skips cancellation so a paying owner is not locked out.
     */
    private void cancelExpiredTrialIfUnpaid(UserAccount owner, Instant now) {
        if (owner.getBillingStatus() != SubscriptionStatus.TRIALING
                || owner.getTrialEndsAt() == null
                || !owner.getTrialEndsAt().isBefore(now)) {
            return;
        }
        if (reconcileBeforeTrialCancel(owner, now)) {
            return;
        }
        owner.setBillingStatus(SubscriptionStatus.CANCELED);
        owner.setBillingAccessUntil(null);
        userAccountRepository.save(owner);
        log.info("Trial expired for owner {} — billing_status set to CANCELED", owner.getId());
        auditService.record(
                AuditEventType.BILLING_TRIAL_EXPIRED,
                null,
                owner.getId(),
                owner.getId(),
                "BILLING",
                Map.of("billingStatus", SubscriptionStatus.CANCELED.name())
        );
    }

    private void finalizeExpiredCancellationAccess(Instant now) {
        List<UserAccount> expiredAccess = userAccountRepository
                .findByBillingStatusAndBillingAccessUntilBefore(SubscriptionStatus.CANCELED, now);
        for (UserAccount owner : expiredAccess) {
            owner.setBillingAccessUntil(null);
            owner.setStripeSubscriptionId(null);
            owner.setMaxRestaurants(1);
            userAccountRepository.save(owner);
            log.info("Paid period ended for canceled owner {} — access closed", owner.getId());
        }
    }

    private void sendTrialEndingReminders(Instant now) {
        Instant windowStart = now.plus(2, ChronoUnit.DAYS);
        Instant windowEnd = now.plus(3, ChronoUnit.DAYS);

        List<UserAccount> nearlyExpired = userAccountRepository
                .findByBillingStatusAndTrialEndsAtBetween(SubscriptionStatus.TRIALING, windowStart, windowEnd);
        for (UserAccount owner : nearlyExpired) {
            try {
                emailService.sendTrialEndingReminder(
                        owner.getEmail(),
                        owner.getFullName(),
                        owner.getTrialEndsAt());
                log.info("Sent trial ending reminder for owner {}", owner.getId());
            } catch (Exception e) {
                log.warn("Failed to send trial reminder for owner {}: {}", owner.getId(), e.getMessage());
            }
        }
    }

    // -------------------------------------------------------------------------
    // Webhook event handlers
    // -------------------------------------------------------------------------

    /**
     * Handles {@code checkout.session.completed}.
     * Activates the owner only when Stripe reports the payment as paid, or the
     * subscription itself is {@code active}. A completed session with a pending
     * payment stores the subscription id and leaves the current status in place.
     */
    @Transactional
    public void handleCheckoutSessionCompleted(Session session) {
        applyCheckoutSession(session, false, "checkout.session.completed");
    }

    /**
     * Handles {@code checkout.session.async_payment_succeeded}.
     * The event itself is Stripe confirming a delayed payment method succeeded.
     */
    @Transactional
    public void handleCheckoutAsyncPaymentSucceeded(Session session) {
        applyCheckoutSession(session, true, "checkout.session.async_payment_succeeded");
    }

    /**
     * Handles {@code checkout.session.async_payment_failed}.
     * Does not activate billing. Emails the owner so they can subscribe again.
     */
    @Transactional
    public void handleCheckoutAsyncPaymentFailed(Session session) {
        String customerId = session.getCustomer();
        Optional<UserAccount> ownerOpt = userAccountRepository.findByStripeCustomerId(customerId);
        if (ownerOpt.isEmpty()) {
            log.warn("checkout.session.async_payment_failed: no owner for Stripe customer {}", customerId);
            return;
        }
        UserAccount owner = ownerOpt.get();
        String subscriptionId = session.getSubscription();
        if (subscriptionId != null && !subscriptionId.isBlank()) {
            owner.setStripeSubscriptionId(subscriptionId);
        }
        userAccountRepository.save(owner);
        log.warn("Checkout async payment failed for owner {} session {}", owner.getId(), session.getId());
        auditService.record(
                AuditEventType.BILLING_INVOICE_FAILED,
                null,
                owner.getId(),
                owner.getId(),
                "BILLING",
                Map.of(
                        "billingStatus", owner.getBillingStatus().name(),
                        "source", "checkout.session.async_payment_failed"
                )
        );
        String reference = session.getId() != null ? session.getId() : "owner-" + owner.getId();
        enqueueCheckoutFailedEmail(owner, reference);
    }

    private void applyCheckoutSession(Session session, boolean paymentConfirmedByEvent, String source) {
        String customerId = session.getCustomer();
        String subscriptionId = session.getSubscription();

        Optional<UserAccount> ownerOpt = userAccountRepository.findByStripeCustomerId(customerId);
        if (ownerOpt.isEmpty()) {
            log.warn("{}: no owner found for Stripe customer {}", source, customerId);
            return;
        }
        UserAccount owner = ownerOpt.get();
        if (subscriptionId != null && !subscriptionId.isBlank()) {
            owner.setStripeSubscriptionId(subscriptionId);
        }

        boolean paid = paymentConfirmedByEvent || isCheckoutPaymentConfirmed(session);
        if (!paid) {
            userAccountRepository.save(owner);
            log.info("Checkout for owner {} stored subscription {} without activating; payment_status={}",
                    owner.getId(), subscriptionId, session.getPaymentStatus());
            auditService.record(
                    AuditEventType.BILLING_SUBSCRIPTION_UPDATED,
                    null,
                    owner.getId(),
                    owner.getId(),
                    "BILLING",
                    Map.of(
                            "billingStatus", owner.getBillingStatus().name(),
                            "source", source,
                            "paymentStatus", session.getPaymentStatus() == null ? "unknown" : session.getPaymentStatus()
                    )
            );
            return;
        }

        activatePaidOwner(owner, subscriptionId, source);
    }

    private void activatePaidOwner(UserAccount owner, String subscriptionId, String source) {
        String auditType = source != null && source.startsWith("invoice.payment_succeeded")
                ? AuditEventType.BILLING_INVOICE_PAID
                : AuditEventType.BILLING_SUBSCRIPTION_UPDATED;
        if (subscriptionId != null && !subscriptionId.isBlank()) {
            owner.setStripeSubscriptionId(subscriptionId);
        }
        owner.setBillingStatus(SubscriptionStatus.ACTIVE);
        owner.setTrialEndsAt(Instant.now());
        owner.setPastDueSince(null);
        owner.setBillingAccessUntil(null);
        userAccountRepository.save(owner);
        log.info("Owner {} subscription activated via {} ({})", owner.getId(), source, subscriptionId);
        auditService.record(
                auditType,
                null,
                owner.getId(),
                owner.getId(),
                "BILLING",
                Map.of("billingStatus", SubscriptionStatus.ACTIVE.name(), "source", source)
        );
        if (owner.getStripeSubscriptionId() != null && !owner.getStripeSubscriptionId().isBlank()) {
            syncOwnerQuotaFromStripe(owner, owner.getStripeSubscriptionId());
        }
    }

    /**
     * True when the Checkout session is paid, or the linked subscription is active
     * (Stripe only moves a subscription to {@code active} after the invoice is paid).
     */
    private boolean isCheckoutPaymentConfirmed(Session session) {
        if (session != null && "paid".equalsIgnoreCase(session.getPaymentStatus())) {
            return true;
        }
        if (session == null) {
            return false;
        }
        String subscriptionId = session.getSubscription();
        if (subscriptionId == null || subscriptionId.isBlank()) {
            return false;
        }
        try {
            Subscription subscription = stripeService.retrieveSubscription(subscriptionId);
            return subscription != null && "active".equalsIgnoreCase(subscription.getStatus());
        } catch (StripeException e) {
            throw new RuntimeException("Failed to confirm checkout payment with Stripe", e);
        }
    }

    /**
     * Handles {@code customer.subscription.updated}.
     * Syncs owner status/subscription id and quota from Stripe.
     */
    @Transactional
    public void handleSubscriptionUpdated(Subscription subscription) {
        String customerId = subscription.getCustomer();

        Optional<UserAccount> ownerOpt = userAccountRepository.findByStripeCustomerId(customerId);
        if (ownerOpt.isEmpty()) {
            log.warn("customer.subscription.updated: no owner for customer {}", customerId);
            return;
        }

        UserAccount owner = ownerOpt.get();
        if (isIncompleteStripeStatus(subscription.getStatus())) {
            applyIncompleteSubscription(owner, subscription, "customer.subscription.updated");
            return;
        }
        if ("canceled".equalsIgnoreCase(subscription.getStatus())) {
            applyCancellation(owner, subscription, Instant.now(), "customer.subscription.updated",
                    AuditEventType.BILLING_SUBSCRIPTION_UPDATED);
            return;
        }

        SubscriptionStatus newStatus = mapStripeStatus(subscription.getStatus());
        owner.setBillingStatus(newStatus);
        owner.setStripeSubscriptionId(subscription.getId());
        owner.setBillingAccessUntil(null);
        applyPastDueTimestampTransition(owner, newStatus, Instant.now());
        if (newStatus == SubscriptionStatus.ACTIVE && owner.getTrialEndsAt() != null) {
            owner.setTrialEndsAt(Instant.now());
        }
        userAccountRepository.save(owner);
        log.info("Owner {} subscription status -> {} (sub={})", owner.getId(), newStatus, subscription.getId());
        auditService.record(
                AuditEventType.BILLING_SUBSCRIPTION_UPDATED,
                null,
                owner.getId(),
                owner.getId(),
                "BILLING",
                Map.of("billingStatus", newStatus.name(), "source", "customer.subscription.updated")
        );

        syncOwnerQuotaFromStripe(owner, subscription.getId());
    }

    /**
     * Best-effort Stripe cancel + local billing scrub for account deletion.
     * Does not persist the owner; caller saves after anonymizing the account.
     */
    public void cancelBillingForAccountDeletion(UserAccount owner) {
        String subscriptionId = owner.getStripeSubscriptionId();
        if (subscriptionId != null && !subscriptionId.isBlank()) {
            try {
                stripeService.cancelSubscriptionImmediately(subscriptionId);
                log.info("Canceled Stripe subscription {} for deleted owner {}", subscriptionId, owner.getId());
            } catch (StripeException ex) {
                log.warn(
                        "Failed to cancel Stripe subscription {} for deleted owner {}: {}",
                        subscriptionId,
                        owner.getId(),
                        ex.getMessage()
                );
            }
        }

        owner.setBillingStatus(SubscriptionStatus.CANCELED);
        owner.setStripeSubscriptionId(null);
        owner.setStripeCustomerId(null);
        owner.setPastDueSince(null);
        owner.setBillingAccessUntil(null);
        owner.setMaxRestaurants(1);
        auditService.record(
                AuditEventType.BILLING_SUBSCRIPTION_DELETED,
                null,
                owner.getId(),
                owner.getId(),
                "BILLING",
                Map.of("billingStatus", SubscriptionStatus.CANCELED.name(), "reason", "ACCOUNT_DELETED")
        );
    }

    /**
     * Handles {@code customer.subscription.deleted}.
     * Marks owner CANCELED, clears subscription ID, and sets base quota.
     */
    @Transactional
    public void handleSubscriptionDeleted(Subscription subscription) {
        String customerId = subscription.getCustomer();

        Optional<UserAccount> ownerOpt = userAccountRepository.findByStripeCustomerId(customerId);
        if (ownerOpt.isEmpty()) {
            log.warn("customer.subscription.deleted: no owner for customer {}", customerId);
            return;
        }

        UserAccount owner = ownerOpt.get();
        applyCancellation(owner, subscription, Instant.now(), "customer.subscription.deleted",
                AuditEventType.BILLING_SUBSCRIPTION_DELETED);
        billingDocuments.creditUnpaidOnCancellation(owner.getId());
    }

    /**
     * Handles {@code invoice.payment_failed}.
     */
    @Transactional
    public void handleInvoicePaymentFailed(Invoice invoice) {
        String customerId = invoice.getCustomer();

        Optional<UserAccount> ownerOpt = userAccountRepository.findByStripeCustomerId(customerId);
        if (ownerOpt.isEmpty()) {
            log.warn("invoice.payment_failed: no owner for customer {}", customerId);
            return;
        }

        UserAccount owner = ownerOpt.get();
        Instant now = Instant.now();
        String subscriptionId = invoice.getSubscription();
        if (subscriptionId != null && !subscriptionId.isBlank()) {
            owner.setStripeSubscriptionId(subscriptionId);
        }

        // A declined first invoice must not open the past-due grace window.
        // That grace is for a subscription that was already paid.
        if ("subscription_create".equals(invoice.getBillingReason())
                && owner.getBillingStatus() == SubscriptionStatus.TRIALING) {
            userAccountRepository.save(owner);
            log.warn("Owner {} first invoice payment failed — subscription not activated", owner.getId());
            auditService.record(
                    AuditEventType.BILLING_INVOICE_FAILED,
                    null,
                    owner.getId(),
                    owner.getId(),
                    "BILLING",
                    Map.of(
                            "billingStatus", owner.getBillingStatus().name(),
                            "source", "invoice.payment_failed",
                            "billingReason", "subscription_create"
                    )
            );
            String reference = invoice.getId() != null ? invoice.getId() : "owner-" + owner.getId();
            enqueueCheckoutFailedEmail(owner, reference);
            return;
        }

        owner.setBillingStatus(SubscriptionStatus.PAST_DUE);
        applyPastDueTimestampTransition(owner, SubscriptionStatus.PAST_DUE, now);
        userAccountRepository.save(owner);
        if (invoice.getId() != null && !invoice.getId().isBlank()) {
            billingDocuments.recordFailedRenewal(owner, invoice.getId(), invoiceQuantity(invoice, owner));
        }
        log.warn("Owner {} payment failed — billing_status set to PAST_DUE", owner.getId());
        auditService.record(
                AuditEventType.BILLING_INVOICE_FAILED,
                null,
                owner.getId(),
                owner.getId(),
                "BILLING",
                Map.of("billingStatus", SubscriptionStatus.PAST_DUE.name())
        );
    }

    /**
     * Handles {@code invoice.payment_succeeded}.
     */
    @Transactional
    public void handleInvoicePaymentSucceeded(Invoice invoice) {
        if (!invoiceIsPaid(invoice)) {
            log.info("invoice.payment_succeeded ignored; invoice {} is not paid", invoice.getId());
            return;
        }
        String customerId = invoice.getCustomer();
        Optional<UserAccount> ownerOpt = userAccountRepository.findByStripeCustomerId(customerId);
        if (ownerOpt.isEmpty()) {
            log.warn("invoice.payment_succeeded: no owner for customer {}", customerId);
            return;
        }

        UserAccount owner = ownerOpt.get();
        if (invoice.getId() != null && !invoice.getId().isBlank()) {
            billingDocuments.issueSubscriptionInvoice(owner, invoice.getId(), invoiceQuantity(invoice, owner));
            billingDocuments.markPaid(invoice.getId());
        }
        String subscriptionId = invoice.getSubscription();
        String source = "invoice.payment_succeeded";
        if (invoice.getBillingReason() != null && !invoice.getBillingReason().isBlank()) {
            source = source + ":" + invoice.getBillingReason();
        }
        activatePaidOwner(owner, subscriptionId, source);
    }

    @Transactional
    public void handleInvoiceFinalized(Invoice invoice) {
        UserAccount owner = ownerForInvoice(invoice);
        if (owner == null || invoice.getId() == null) {
            return;
        }
        billingDocuments.issueSubscriptionInvoice(owner, invoice.getId(), invoiceQuantity(invoice, owner));
    }

    @Transactional
    public void handleInvoiceVoided(Invoice invoice) {
        UserAccount owner = ownerForInvoice(invoice);
        if (owner == null || invoice.getId() == null) {
            return;
        }
        billingDocuments.markVoided(owner, invoice.getId(), invoiceQuantity(invoice, owner));
    }

    public void handleInvoiceDeleted(Invoice invoice) {
        billingDocuments.ignoreDeletedDraft(invoice == null ? null : invoice.getId());
    }

    /**
     * Re-checks VIES and updates the Stripe customer before a renewal invoice is finalised.
     * Manual tax rates only; Stripe Tax stays disabled.
     */
    @Transactional
    public void handleInvoiceCreated(Invoice invoice) {
        if (invoice == null || invoice.getBillingReason() == null
                || !invoice.getBillingReason().startsWith("subscription")) {
            return;
        }
        UserAccount owner = ownerForInvoice(invoice);
        if (owner == null) {
            return;
        }
        StripeTaxInstruction tax = vatProfileService.recheck(owner);
        try {
            if (owner.getStripeCustomerId() != null && !owner.getStripeCustomerId().isBlank()) {
                stripeService.applyCustomerTax(owner.getStripeCustomerId(), tax);
            }
            if (owner.getStripeSubscriptionId() != null && !owner.getStripeSubscriptionId().isBlank()) {
                stripeService.applySubscriptionTax(owner.getStripeSubscriptionId(), tax);
            }
            if (invoice.getId() != null && "draft".equals(invoice.getStatus())) {
                stripeService.applyDraftInvoiceTax(invoice.getId(), tax);
            }
        } catch (StripeException e) {
            throw new RuntimeException("Failed to apply VAT before the invoice was finalised", e);
        }
    }

    @Transactional
    public void handleChargeRefunded(Charge charge) {
        if (charge == null || charge.getInvoice() == null || charge.getInvoice().isBlank()) {
            return;
        }
        Long refunded = charge.getAmountRefunded();
        if (refunded == null || refunded <= 0 || refunded > Integer.MAX_VALUE) {
            return;
        }
        String key = "refund-" + (charge.getId() == null ? charge.getInvoice() : charge.getId()) + "-" + refunded;
        billingDocuments.creditRefund(charge.getInvoice(), refunded.intValue(), key);
    }

    public OwnerTaxProfileResponse getTaxProfile(Restaurant restaurant) {
        return vatProfileService.view(resolveOwnerForRestaurant(restaurant.getId()));
    }

    @Transactional
    public OwnerTaxProfileResponse updateTaxProfile(Restaurant restaurant, OwnerTaxProfileRequest request) {
        return vatProfileService.update(resolveOwnerForRestaurant(restaurant.getId()), request);
    }

    // -------------------------------------------------------------------------
    // Idempotency helpers
    // -------------------------------------------------------------------------

    /**
     * Atomically claim a Stripe event for processing.
     * Returns true when this node should handle the event (new claim, or reclaim of
     * {@code failed} / stale {@code processing} rows so Stripe retries work).
     * Returns false when the event is already {@code done} or actively {@code processing}.
     */
    @Transactional
    public boolean tryClaimEvent(String eventId, String eventType) {
        int inserted = jdbcTemplate.update(
                "INSERT INTO stripe_webhook_event(event_id, event_type, status, processed_at) " +
                        "VALUES (?, ?, 'processing', now()) ON CONFLICT (event_id) DO NOTHING",
                eventId, eventType
        );
        if (inserted == 1) {
            return true;
        }

        int reclaimed = jdbcTemplate.update(
                "UPDATE stripe_webhook_event " +
                        "SET status = 'processing', event_type = ?, processed_at = now() " +
                        "WHERE event_id = ? AND (" +
                        "  status = 'failed' OR " +
                        "  (status = 'processing' AND processed_at < now() - interval '5 minutes')" +
                        ")",
                eventType, eventId
        );
        return reclaimed == 1;
    }

    /**
     * @deprecated Prefer {@link #tryClaimEvent(String, String)} + {@link #markEventDone(String)}.
     */
    @Deprecated
    @Transactional
    public boolean tryMarkProcessed(String eventId, String eventType) {
        return tryClaimEvent(eventId, eventType);
    }

    @Transactional
    public void markEventDone(String eventId) {
        jdbcTemplate.update(
                "UPDATE stripe_webhook_event SET status = 'done', processed_at = now() WHERE event_id = ?",
                eventId
        );
    }

    @Transactional
    public void markEventFailed(String eventId) {
        jdbcTemplate.update(
                "UPDATE stripe_webhook_event SET status = 'failed', processed_at = now() WHERE event_id = ?",
                eventId
        );
    }

    /**
     * Fallback confirmation path for checkout success redirects.
     * This allows the UI to activate billing immediately even if webhook delivery
     * is delayed.
     */
    @Transactional
    public void confirmCheckoutSession(Long ownerUserId, String sessionId) {
        if (ownerUserId == null || sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("ownerUserId and sessionId are required");
        }

        UserAccount owner = userAccountRepository.findById(ownerUserId)
                .orElseThrow(() -> new IllegalStateException("Owner not found: " + ownerUserId));

        try {
            Session session = stripeService.retrieveCheckoutSession(sessionId);
            String customerId = session.getCustomer();
            if (customerId == null || customerId.isBlank()) {
                throw new IllegalStateException("Checkout session has no customer");
            }

            if (owner.getStripeCustomerId() != null && !owner.getStripeCustomerId().equals(customerId)) {
                throw new IllegalStateException("Checkout session does not belong to authenticated owner");
            }
            if (owner.getStripeCustomerId() == null) {
                owner.setStripeCustomerId(customerId);
                userAccountRepository.save(owner);
            }

            if (!isCheckoutPaymentConfirmed(session)) {
                if (session.getSubscription() != null && !session.getSubscription().isBlank()) {
                    owner.setStripeSubscriptionId(session.getSubscription());
                    userAccountRepository.save(owner);
                } else {
                    reconcileOwnerFromStripe(owner);
                }
                throw new ValidationException(
                        "Stripe has not confirmed this payment yet. "
                                + "If you used a delayed payment method, billing stays inactive until the payment succeeds."
                );
            }

            handleCheckoutSessionCompleted(session);
        } catch (StripeException e) {
            throw new RuntimeException("Failed to confirm checkout session", e);
        }
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private UserAccount ownerForInvoice(Invoice invoice) {
        if (invoice == null || invoice.getCustomer() == null) {
            return null;
        }
        return userAccountRepository.findByStripeCustomerId(invoice.getCustomer()).orElse(null);
    }

    private int invoiceQuantity(Invoice invoice, UserAccount owner) {
        try {
            if (invoice.getLines() != null && invoice.getLines().getData() != null) {
                long sum = 0;
                for (var line : invoice.getLines().getData()) {
                    if (line.getQuantity() != null && line.getQuantity() > 0) {
                        sum += line.getQuantity();
                    }
                }
                if (sum >= 1 && sum <= Integer.MAX_VALUE) {
                    return (int) sum;
                }
            }
        } catch (RuntimeException ignored) {
            log.debug("Invoice {} has no line quantities; using owner capacity", invoice.getId());
        }
        return Math.max(1, owner.getMaxRestaurants());
    }

    private UserAccount resolveOwnerForRestaurant(Long restaurantId) {
        List<UserRestaurant> owners = userRestaurantRepository
                .findByRestaurantIdAndRoleWithUser(restaurantId, RestaurantRole.OWNER);
        if (owners.isEmpty() || owners.get(0).getUser() == null) {
            throw new IllegalStateException("No owner found for restaurant " + restaurantId);
        }
        return owners.get(0).getUser();
    }

    private String ensureStripeCustomer(UserAccount owner, Restaurant restaurant, StripeTaxInstruction tax)
            throws StripeException {
        if (owner.getStripeCustomerId() != null && !owner.getStripeCustomerId().isBlank()) {
            stripeService.applyCustomerTax(owner.getStripeCustomerId(), tax);
            return owner.getStripeCustomerId();
        }

        String ownerEmail = owner.getEmail() != null ? owner.getEmail() : "unknown@example.test";
        String ownerName = owner.getFullName() != null && !owner.getFullName().isBlank()
                ? owner.getFullName()
                : ownerEmail;

        Customer customer = stripeService.createCustomer(ownerEmail, ownerName, restaurant.getId(), tax);
        owner.setStripeCustomerId(customer.getId());
        userAccountRepository.save(owner);
        log.info("Created Stripe customer {} for owner {}", customer.getId(), owner.getId());
        return customer.getId();
    }

    private long desiredSubscriptionQuantity(Long ownerUserId) {
        long activeOwned = countActiveOwnedRestaurants(ownerUserId);
        return Math.max(1L, activeOwned);
    }

    private long countActiveOwnedRestaurants(Long ownerUserId) {
        long activeOwned = userRestaurantRepository.countByUser_IdAndRoleAndRestaurant_Status(
                ownerUserId, RestaurantRole.OWNER, RestaurantStatus.ACTIVE);
        return Math.max(0L, activeOwned);
    }

    private BillingStatusResponse buildBillingStatus(UserAccount owner) {
        int activeRestaurantCount = (int) Math.min(Integer.MAX_VALUE, countActiveOwnedRestaurants(owner.getId()));
        return new BillingStatusResponse(
                owner.getBillingStatus(),
                owner.getTrialEndsAt(),
                owner.getStripeCustomerId(),
                owner.getStripeSubscriptionId(),
                ownerAllowsBillingAccess(owner, Instant.now()),
                Math.max(1, owner.getMaxRestaurants()),
                activeRestaurantCount,
                owner.getBillingAccessUntil()
        );
    }

    private void reconcileOwnerFromStripe(UserAccount owner) {
        if (owner.getStripeCustomerId() == null || owner.getStripeCustomerId().isBlank()) {
            return;
        }
        try {
            Subscription subscription = resolveCurrentOwnerSubscription(owner);
            if (subscription == null) {
                return;
            }

            if (isIncompleteStripeStatus(subscription.getStatus())) {
                applyIncompleteSubscription(owner, subscription, null);
                return;
            }
            if ("canceled".equalsIgnoreCase(subscription.getStatus())) {
                applyCancellation(owner, subscription, Instant.now(), "stripe-reconcile",
                        AuditEventType.BILLING_SUBSCRIPTION_UPDATED);
                return;
            }

            owner.setStripeSubscriptionId(subscription.getId());
            SubscriptionStatus reconciledStatus = mapStripeStatus(subscription.getStatus());
            owner.setBillingStatus(reconciledStatus);
            owner.setBillingAccessUntil(null);
            applyPastDueTimestampTransition(owner, reconciledStatus, Instant.now());
            if (owner.getBillingStatus() == SubscriptionStatus.ACTIVE && owner.getTrialEndsAt() != null) {
                owner.setTrialEndsAt(Instant.now());
            }
            owner.setMaxRestaurants(Math.max(1, resolveSubscriptionQuantity(subscription)));
            userAccountRepository.save(owner);
        } catch (StripeException e) {
            log.warn("Failed to reconcile owner {} billing from Stripe: {}", owner.getId(), e.getMessage());
        }
    }

    /**
     * Whether the owner may use guest booking and other billing-guarded features.
     * PAST_DUE keeps access for {@link #PAST_DUE_GRACE_PERIOD} from {@code past_due_since}.
     */
    boolean ownerAllowsBillingAccess(UserAccount owner, Instant now) {
        SubscriptionStatus status = owner.getBillingStatus();
        if (status == SubscriptionStatus.CANCELED) {
            Instant until = owner.getBillingAccessUntil();
            return until != null && now.isBefore(until);
        }
        if (!status.allowsAccess()) {
            return false;
        }
        if (status != SubscriptionStatus.PAST_DUE) {
            return true;
        }
        Instant pastDueSince = owner.getPastDueSince();
        if (pastDueSince == null) {
            return true;
        }
        return now.isBefore(pastDueSince.plus(PAST_DUE_GRACE_PERIOD));
    }

    private void applyPastDueTimestampTransition(UserAccount owner, SubscriptionStatus newStatus, Instant now) {
        if (newStatus == SubscriptionStatus.ACTIVE || newStatus == SubscriptionStatus.TRIALING) {
            owner.setPastDueSince(null);
        } else if (newStatus == SubscriptionStatus.PAST_DUE && owner.getPastDueSince() == null) {
            owner.setPastDueSince(now);
            enqueuePastDueEmail(owner, now);
        }
    }

    private Subscription resolveCurrentOwnerSubscription(UserAccount owner) throws StripeException {
        if (owner.getStripeSubscriptionId() != null && !owner.getStripeSubscriptionId().isBlank()) {
            return stripeService.retrieveSubscription(owner.getStripeSubscriptionId());
        }
        List<Subscription> subscriptions = stripeService.listSubscriptionsForCustomer(owner.getStripeCustomerId());
        if (subscriptions == null || subscriptions.isEmpty()) {
            return null;
        }
        for (Subscription subscription : subscriptions) {
            if (isBillableStripeStatus(subscription.getStatus())) {
                return subscription;
            }
        }
        return subscriptions.get(0);
    }

    private void syncOwnerQuotaFromStripe(UserAccount owner, String subscriptionId) {
        if (subscriptionId == null || subscriptionId.isBlank()) {
            owner.setMaxRestaurants(1);
            userAccountRepository.save(owner);
            return;
        }
        try {
            Subscription snapshot = stripeService.retrieveSubscription(subscriptionId);
            if (snapshot == null || !isBillableStripeStatus(snapshot.getStatus())) {
                owner.setMaxRestaurants(1);
            } else {
                owner.setMaxRestaurants(Math.max(1, resolveSubscriptionQuantity(snapshot)));
            }
            userAccountRepository.save(owner);
            log.info("Owner {} quota synced to {} from subscription {}", owner.getId(),
                    owner.getMaxRestaurants(), subscriptionId);
        } catch (StripeException e) {
            throw new RuntimeException(
                    "Failed to reconcile owner quota from Stripe subscription " + subscriptionId, e);
        }
    }

    private boolean isBillableStripeStatus(String status) {
        if (status == null) {
            return false;
        }
        return BILLABLE_STRIPE_SUBSCRIPTION_STATUSES.contains(status.toLowerCase());
    }

    /** True when the owner already has a live Stripe subscription that should be quantity-updated. */
    private boolean hasBillableSubscription(UserAccount owner) {
        if (owner.getStripeSubscriptionId() == null || owner.getStripeSubscriptionId().isBlank()) {
            return false;
        }
        if (owner.getBillingStatus() == SubscriptionStatus.CANCELED
                && hasRemainingPaidAccess(owner, Instant.now())) {
            return true;
        }
        SubscriptionStatus status = owner.getBillingStatus();
        return status == SubscriptionStatus.ACTIVE
                || status == SubscriptionStatus.PAST_DUE
                || status == SubscriptionStatus.UNPAID
                || status == SubscriptionStatus.PAUSED
                || status == SubscriptionStatus.TRIALING;
    }

    private int resolveSubscriptionQuantity(Subscription subscription) {
        if (subscription.getItems() == null || subscription.getItems().getData() == null
                || subscription.getItems().getData().isEmpty()) {
            return 1;
        }
        Long quantity = subscription.getItems().getData().get(0).getQuantity();
        if (quantity == null || quantity < 1) {
            return 1;
        }
        return quantity > Integer.MAX_VALUE ? Integer.MAX_VALUE : quantity.intValue();
    }

    private SubscriptionStatus mapStripeStatus(String stripeStatus) {
        if (stripeStatus == null) {
            log.warn("Stripe subscription status was null");
            return SubscriptionStatus.PAST_DUE;
        }
        return switch (stripeStatus) {
            case "active" -> SubscriptionStatus.ACTIVE;
            case "trialing" -> SubscriptionStatus.TRIALING;
            case "past_due" -> SubscriptionStatus.PAST_DUE;
            case "canceled" -> SubscriptionStatus.CANCELED;
            case "unpaid" -> SubscriptionStatus.UNPAID;
            case "paused" -> SubscriptionStatus.PAUSED;
            // First invoice never collected. Must not use the past-due grace window.
            case "incomplete", "incomplete_expired" -> SubscriptionStatus.UNPAID;
            default -> {
                log.warn("Unrecognised Stripe subscription status: {}", stripeStatus);
                yield SubscriptionStatus.PAST_DUE;
            }
        };
    }

    private boolean invoiceIsPaid(Invoice invoice) {
        if (invoice == null) {
            return false;
        }
        if (Boolean.TRUE.equals(invoice.getPaid())) {
            return true;
        }
        return "paid".equalsIgnoreCase(invoice.getStatus());
    }

    private boolean isIncompleteStripeStatus(String stripeStatus) {
        return "incomplete".equalsIgnoreCase(stripeStatus)
                || "incomplete_expired".equalsIgnoreCase(stripeStatus);
    }

    private boolean hasRemainingPaidAccess(UserAccount owner, Instant now) {
        Instant until = owner.getBillingAccessUntil();
        return until != null && until.isAfter(now);
    }

    /**
     * @return true when the expired trial must not be flipped to a hard cancel
     */
    private boolean reconcileBeforeTrialCancel(UserAccount owner, Instant now) {
        boolean hasCustomer = owner.getStripeCustomerId() != null && !owner.getStripeCustomerId().isBlank();
        boolean hasSubscription = owner.getStripeSubscriptionId() != null && !owner.getStripeSubscriptionId().isBlank();
        if (!hasCustomer && !hasSubscription) {
            return false;
        }
        try {
            Subscription subscription = resolveCurrentOwnerSubscription(owner);
            if (subscription == null || subscription.getStatus() == null) {
                return false;
            }
            String status = subscription.getStatus();
            if ("active".equalsIgnoreCase(status)) {
                adoptLivePaidSubscription(owner, subscription, now);
                return true;
            }
            if ("past_due".equalsIgnoreCase(status)) {
                owner.setStripeSubscriptionId(subscription.getId());
                owner.setBillingStatus(SubscriptionStatus.PAST_DUE);
                owner.setBillingAccessUntil(null);
                applyPastDueTimestampTransition(owner, SubscriptionStatus.PAST_DUE, now);
                owner.setMaxRestaurants(Math.max(1, resolveSubscriptionQuantity(subscription)));
                userAccountRepository.save(owner);
                log.info("Trial expiry kept owner {} on PAST_DUE from Stripe subscription {}",
                        owner.getId(), subscription.getId());
                auditService.record(
                        AuditEventType.BILLING_SUBSCRIPTION_UPDATED,
                        null,
                        owner.getId(),
                        owner.getId(),
                        "BILLING",
                        Map.of(
                                "billingStatus", SubscriptionStatus.PAST_DUE.name(),
                                "source", "trial-expiry-reconcile"
                        )
                );
                return true;
            }
            Instant periodEnd = paidPeriodEnd(subscription);
            if ("canceled".equalsIgnoreCase(status) && periodEnd != null && periodEnd.isAfter(now)) {
                applyCancellation(owner, subscription, now, "trial-expiry-reconcile",
                        AuditEventType.BILLING_SUBSCRIPTION_UPDATED);
                return true;
            }
            return false;
        } catch (StripeException e) {
            log.warn("Stripe reconcile failed during trial expiry for owner {}: {}",
                    owner.getId(), e.getMessage());
            // A linked subscription may already be paid. Do not lock the owner out
            // when Stripe cannot be reached.
            return hasSubscription;
        }
    }

    private void adoptLivePaidSubscription(UserAccount owner, Subscription subscription, Instant now) {
        owner.setStripeSubscriptionId(subscription.getId());
        owner.setBillingStatus(SubscriptionStatus.ACTIVE);
        owner.setPastDueSince(null);
        owner.setBillingAccessUntil(null);
        if (owner.getTrialEndsAt() != null) {
            owner.setTrialEndsAt(now);
        }
        owner.setMaxRestaurants(Math.max(1, resolveSubscriptionQuantity(subscription)));
        userAccountRepository.save(owner);
        log.info("Trial expiry skipped for owner {} — Stripe subscription {} is active",
                owner.getId(), subscription.getId());
        auditService.record(
                AuditEventType.BILLING_SUBSCRIPTION_UPDATED,
                null,
                owner.getId(),
                owner.getId(),
                "BILLING",
                Map.of(
                        "billingStatus", SubscriptionStatus.ACTIVE.name(),
                        "source", "trial-expiry-reconcile"
                )
        );
    }

    private void applyIncompleteSubscription(UserAccount owner, Subscription subscription, String auditSource) {
        if (subscription.getId() != null && !subscription.getId().isBlank()) {
            owner.setStripeSubscriptionId(subscription.getId());
        }
        if (owner.getBillingStatus() != SubscriptionStatus.TRIALING) {
            owner.setBillingStatus(SubscriptionStatus.UNPAID);
            owner.setBillingAccessUntil(null);
        }
        userAccountRepository.save(owner);
        log.info("Owner {} Stripe subscription {} is {} — not activated",
                owner.getId(), subscription.getId(), subscription.getStatus());
        if (auditSource != null) {
            auditService.record(
                    AuditEventType.BILLING_SUBSCRIPTION_UPDATED,
                    null,
                    owner.getId(),
                    owner.getId(),
                    "BILLING",
                    Map.of(
                            "billingStatus", owner.getBillingStatus().name(),
                            "source", auditSource,
                            "stripeStatus", subscription.getStatus() == null ? "unknown" : subscription.getStatus()
                    )
            );
        }
    }

    /**
     * Customer cancellation keeps access until {@code current_period_end} when that
     * instant is still in the future. Terms: access continues until the end of the
     * current billing period.
     */
    private void applyCancellation(UserAccount owner,
                                   Subscription subscription,
                                   Instant now,
                                   String source,
                                   String auditEventType) {
        Instant periodEnd = paidPeriodEnd(subscription);
        Instant previousUntil = owner.getBillingAccessUntil();
        SubscriptionStatus previousStatus = owner.getBillingStatus();
        boolean keepAccess = periodEnd != null && periodEnd.isAfter(now);

        owner.setBillingStatus(SubscriptionStatus.CANCELED);
        owner.setPastDueSince(null);
        if (keepAccess) {
            owner.setBillingAccessUntil(periodEnd);
            if (subscription.getId() != null && !subscription.getId().isBlank()) {
                owner.setStripeSubscriptionId(subscription.getId());
            }
            log.info("Owner {} subscription canceled; access continues until {}", owner.getId(), periodEnd);
        } else {
            owner.setBillingAccessUntil(null);
            owner.setStripeSubscriptionId(null);
            owner.setMaxRestaurants(1);
            log.info("Owner {} subscription canceled; paid period already ended", owner.getId());
        }
        userAccountRepository.save(owner);

        boolean changed = previousStatus != SubscriptionStatus.CANCELED
                || !Objects.equals(previousUntil, owner.getBillingAccessUntil());
        if (!changed && "stripe-reconcile".equals(source)) {
            return;
        }
        auditService.record(
                auditEventType,
                null,
                owner.getId(),
                owner.getId(),
                "BILLING",
                Map.of(
                        "billingStatus", SubscriptionStatus.CANCELED.name(),
                        "source", source,
                        "accessUntil", keepAccess ? periodEnd.toString() : ""
                )
        );
    }

    private Instant paidPeriodEnd(Subscription subscription) {
        if (subscription == null || subscription.getCurrentPeriodEnd() == null) {
            return null;
        }
        long epochSeconds = subscription.getCurrentPeriodEnd();
        if (epochSeconds <= 0) {
            return null;
        }
        return Instant.ofEpochSecond(epochSeconds);
    }

    private void enqueuePastDueEmail(UserAccount owner, Instant now) {
        String day = LocalDate.ofInstant(now, ZoneOffset.UTC).toString();
        enqueueBillingPaymentProblem(
                owner,
                BillingPaymentEmailComposer.KIND_PAST_DUE,
                (int) PAST_DUE_GRACE_PERIOD.toDays(),
                dedupKey("billing-past-due-" + owner.getId() + "-" + day)
        );
    }

    private void enqueueCheckoutFailedEmail(UserAccount owner, String reference) {
        String safeRef = reference == null || reference.isBlank() ? "owner-" + owner.getId() : reference;
        enqueueBillingPaymentProblem(
                owner,
                BillingPaymentEmailComposer.KIND_CHECKOUT_FAILED,
                0,
                dedupKey("billing-checkout-failed-" + safeRef)
        );
    }

    private void enqueueBillingPaymentProblem(UserAccount owner, String kind, int graceDays, String dedupKey) {
        if (owner.getId() == null) {
            log.warn("Skipping billing payment email — owner id is missing");
            return;
        }
        if (owner.getEmail() == null || owner.getEmail().isBlank()) {
            log.warn("Skipping billing payment email for owner {} — no email address", owner.getId());
            return;
        }
        outboxService.enqueue(
                "BILLING",
                owner.getId(),
                BillingPaymentProblemEmail.EVENT_TYPE,
                new BillingPaymentProblemEmail(owner.getEmail(), owner.getFullName(), kind, graceDays),
                dedupKey
        );
    }

    private String dedupKey(String raw) {
        if (raw == null) {
            return "billing-payment-problem";
        }
        return raw.length() <= 128 ? raw : raw.substring(0, 128);
    }
}
