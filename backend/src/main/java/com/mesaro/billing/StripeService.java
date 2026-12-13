package com.mesaro.billing;

import com.mesaro.billing.vat.StripeTaxInstruction;
import com.mesaro.billing.vat.StripeTaxParams;
import com.stripe.Stripe;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Customer;
import com.stripe.model.Event;
import com.stripe.model.Invoice;
import com.stripe.model.Subscription;
import com.stripe.model.TaxId;
import com.stripe.model.TaxRate;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.net.Webhook;
import com.stripe.param.CustomerUpdateParams;
import com.stripe.param.InvoiceUpdateParams;
import com.stripe.param.SubscriptionCancelParams;
import com.stripe.param.SubscriptionListParams;
import com.stripe.param.SubscriptionUpdateParams;
import com.stripe.param.TaxIdCreateParams;
import com.stripe.param.TaxRateCreateParams;
import com.stripe.param.TaxRateListParams;
import com.stripe.param.common.EmptyParam;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thin wrapper around the Stripe Java SDK.
 * <p>
 * All methods throw {@link StripeException} — callers (typically
 * {@link BillingService}) are responsible for translating these into
 * application-level errors.
 * </p>
 * <p>
 * The Stripe secret key is configured once via {@link PostConstruct}; all
 * subsequent API calls use it automatically.
 * </p>
 */
@Service
public class StripeService {

    private static final Logger log = LoggerFactory.getLogger(StripeService.class);

    private final StripeProperties properties;
    private final Map<Boolean, String> spanishTaxRateIds = new ConcurrentHashMap<>();

    public StripeService(StripeProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    void init() {
        Stripe.apiKey = properties.getSecretKey();
        log.info("Stripe SDK initialised (live-mode={})",
                properties.getSecretKey().startsWith("sk_live_"));
    }

    // -------------------------------------------------------------------------
    // Customer
    // -------------------------------------------------------------------------

    /**
     * Creates a new Stripe Customer for an owner account.
     * Metadata keeps the first restaurant id for support tracing; billing is owner-scoped.
     */
    public Customer createCustomer(String email, String name, Long restaurantId, StripeTaxInstruction tax)
            throws StripeException {
        return Customer.create(StripeTaxParams.customer(email, name, restaurantId, tax));
    }

    /**
     * Sets manual tax (or reverse charge) on an existing customer. Does not enable Stripe Tax.
     */
    public void applyCustomerTax(String stripeCustomerId, StripeTaxInstruction tax) throws StripeException {
        Customer customer = Customer.retrieve(stripeCustomerId);
        customer.update(StripeTaxParams.customerUpdate(tax));
        if (tax.vatNumberForStripe() != null) {
            ensureEuVatId(stripeCustomerId, tax.vatNumberForStripe());
        }
    }

    /**
     * Puts the Spanish IVA rate on the subscription, or clears rates when the customer is reverse-charged.
     */
    public void applySubscriptionTax(String subscriptionId, StripeTaxInstruction tax) throws StripeException {
        Subscription subscription = Subscription.retrieve(subscriptionId);
        SubscriptionUpdateParams.Builder builder = SubscriptionUpdateParams.builder()
                .setProrationBehavior(SubscriptionUpdateParams.ProrationBehavior.NONE);
        if (tax.applySpanishTaxRate()) {
            builder.addDefaultTaxRate(ensureSpanishIvaTaxRate(tax.spanishTaxInclusive()));
        } else {
            builder.setDefaultTaxRates(EmptyParam.EMPTY);
        }
        subscription.update(builder.build());
    }

    /**
     * Updates a still-draft invoice so the PDF footer matches the VAT decision.
     */
    public void applyDraftInvoiceTax(String invoiceId, StripeTaxInstruction tax) throws StripeException {
        Invoice invoice = Invoice.retrieve(invoiceId);
        if (invoice.getStatus() != null && !"draft".equals(invoice.getStatus())) {
            return;
        }
        InvoiceUpdateParams.Builder builder = InvoiceUpdateParams.builder();
        if (tax.invoiceFooter() != null) {
            builder.setFooter(tax.invoiceFooter());
        }
        if (tax.applySpanishTaxRate()) {
            builder.addDefaultTaxRate(ensureSpanishIvaTaxRate(tax.spanishTaxInclusive()));
        } else {
            builder.setDefaultTaxRates(EmptyParam.EMPTY);
        }
        invoice.update(builder.build());
    }

    /**
     * Syncs the customer's email in Stripe (e.g. after a profile update).
     */
    public void updateCustomerEmail(String stripeCustomerId, String newEmail) throws StripeException {
        Customer customer = Customer.retrieve(stripeCustomerId);
        customer.update(CustomerUpdateParams.builder().setEmail(newEmail).build());
    }

    // -------------------------------------------------------------------------
    // Checkout Session (subscription sign-up)
    // -------------------------------------------------------------------------

    /**
     * Creates a Stripe Checkout Session in {@code subscription} mode.
     * <p>
     * Use an idempotency key derived from the user ID + timestamp to prevent
     * double charges on network retries.
     * </p>
     *
     * @param stripeCustomerId existing Stripe Customer ID
     * @param idempotencyKey   unique key for this request attempt
     */
    public Session createCheckoutSession(String stripeCustomerId,
                                         long quantity,
                                         String idempotencyKey,
                                         StripeTaxInstruction tax) throws StripeException {
        String taxRateId = null;
        if (tax != null && tax.applySpanishTaxRate()) {
            taxRateId = ensureSpanishIvaTaxRate(tax.spanishTaxInclusive());
        }
        com.stripe.param.checkout.SessionCreateParams params = StripeTaxParams.checkout(
                properties, stripeCustomerId, quantity, tax, taxRateId);

        RequestOptions options = RequestOptions.builder()
                .setIdempotencyKey(idempotencyKey)
                .build();

        return Session.create(params, options);
    }

    // -------------------------------------------------------------------------
    // Customer Portal (self-service billing management)
    // -------------------------------------------------------------------------

    /**
     * Creates a Stripe Billing Portal session for the given customer.
     * The returned URL is single-use and expires after a short time.
     */
    public com.stripe.model.billingportal.Session createPortalSession(
            String stripeCustomerId) throws StripeException {
        com.stripe.param.billingportal.SessionCreateParams params =
                com.stripe.param.billingportal.SessionCreateParams.builder()
                        .setCustomer(stripeCustomerId)
                        .setReturnUrl(properties.getPortalReturnUrl())
                        .build();
        return com.stripe.model.billingportal.Session.create(params);
    }

    // -------------------------------------------------------------------------
    // Subscription management
    // -------------------------------------------------------------------------

    /**
     * Cancels a subscription immediately. Used when an account is deleted, so Stripe
     * stops billing a removed customer. Customer cancellation keeps the paid period;
     * that path is {@link #cancelSubscriptionAtPeriodEnd(String)} plus webhook handling.
     */
    public Subscription cancelSubscriptionImmediately(String subscriptionId) throws StripeException {
        Subscription subscription = Subscription.retrieve(subscriptionId);
        SubscriptionCancelParams params = SubscriptionCancelParams.builder()
                .build();
        return subscription.cancel(params);
    }

    /**
     * Schedules cancellation at {@code current_period_end}. The subscription stays
     * active until then; Stripe later sends {@code customer.subscription.deleted}.
     */
    public Subscription cancelSubscriptionAtPeriodEnd(String subscriptionId) throws StripeException {
        Subscription subscription = Subscription.retrieve(subscriptionId);
        SubscriptionUpdateParams params = SubscriptionUpdateParams.builder()
                .setCancelAtPeriodEnd(true)
                .build();
        return subscription.update(params);
    }

    /**
     * Retrieves the latest subscription snapshot from Stripe.
     * Callers should use this as the source of truth for quantity/status sync.
     */
    public Subscription retrieveSubscription(String subscriptionId) throws StripeException {
        return Subscription.retrieve(subscriptionId);
    }

    /**
     * Updates the quantity on the first subscription item.
     * This application uses a single-price subscription, so one item is expected.
     */
    public Subscription updateSubscriptionQuantity(String subscriptionId, long quantity) throws StripeException {
        Subscription subscription = Subscription.retrieve(subscriptionId);
        if (subscription.getItems() == null
                || subscription.getItems().getData() == null
                || subscription.getItems().getData().isEmpty()) {
            throw new IllegalStateException("Subscription has no items: " + subscriptionId);
        }
        String itemId = subscription.getItems().getData().get(0).getId();
        SubscriptionUpdateParams params = SubscriptionUpdateParams.builder()
                .addItem(SubscriptionUpdateParams.Item.builder()
                        .setId(itemId)
                        .setQuantity(Math.max(1L, quantity))
                        .build())
                .setProrationBehavior(SubscriptionUpdateParams.ProrationBehavior.CREATE_PRORATIONS)
                .build();
        return subscription.update(params);
    }

    /**
     * Retrieves a checkout session by ID.
     */
    public Session retrieveCheckoutSession(String sessionId) throws StripeException {
        return Session.retrieve(sessionId);
    }

    /**
     * Lists subscriptions for a Stripe customer (most recent first by API default).
     */
    public List<Subscription> listSubscriptionsForCustomer(String customerId) throws StripeException {
        SubscriptionListParams params = SubscriptionListParams.builder()
                .setCustomer(customerId)
                .setStatus(SubscriptionListParams.Status.ALL)
                .setLimit(10L)
                .build();
        return Subscription.list(params).getData();
    }

    // -------------------------------------------------------------------------
    // Webhook signature verification
    // -------------------------------------------------------------------------

    /**
     * Constructs and verifies a Stripe Event from a raw webhook payload.
     *
     * @param rawPayload   the raw request body string (must NOT be parsed first)
     * @param sigHeader    the value of the {@code Stripe-Signature} HTTP header
     * @return the verified {@link Event}
     * @throws SignatureVerificationException if the signature is invalid
     */
    public Event constructWebhookEvent(String rawPayload, String sigHeader)
            throws SignatureVerificationException {
        return Webhook.constructEvent(rawPayload, sigHeader, properties.getWebhookSecret());
    }

    /**
     * Finds or creates the manual 21% Spanish IVA rate. Stripe Tax is not used.
     */
    public String ensureSpanishIvaTaxRate(boolean inclusive) throws StripeException {
        String cached = spanishTaxRateIds.get(inclusive);
        if (cached != null) {
            return cached;
        }
        String marker = inclusive ? "es-iva-21-inclusive" : "es-iva-21-exclusive";
        TaxRateListParams listParams = TaxRateListParams.builder().setActive(true).setLimit(100L).build();
        for (TaxRate rate : TaxRate.list(listParams).getData()) {
            Map<String, String> metadata = rate.getMetadata();
            if (metadata != null && marker.equals(metadata.get("agasari_tax"))) {
                spanishTaxRateIds.put(inclusive, rate.getId());
                return rate.getId();
            }
        }
        TaxRate created = TaxRate.create(TaxRateCreateParams.builder()
                .setDisplayName("IVA")
                .setDescription(inclusive ? "Spanish IVA 21% included in price" : "Spanish IVA 21%")
                .setPercentage(new BigDecimal("21"))
                .setInclusive(inclusive)
                .setCountry("ES")
                .setJurisdiction("ES")
                .putMetadata("agasari_tax", marker)
                .build());
        spanishTaxRateIds.put(inclusive, created.getId());
        return created.getId();
    }

    private void ensureEuVatId(String customerId, String vatNumber) throws StripeException {
        try {
            TaxId.create(TaxIdCreateParams.builder()
                    .setType(TaxIdCreateParams.Type.EU_VAT)
                    .setValue(vatNumber)
                    .setOwner(TaxIdCreateParams.Owner.builder()
                            .setType(TaxIdCreateParams.Owner.Type.CUSTOMER)
                            .setCustomer(customerId)
                            .build())
                    .build());
        } catch (StripeException ex) {
            String code = ex.getCode();
            if ("resource_already_exists".equals(code)) {
                return;
            }
            String message = ex.getMessage() == null ? "" : ex.getMessage().toLowerCase();
            if (message.contains("already exists") || message.contains("already been")) {
                return;
            }
            throw ex;
        }
    }
}
