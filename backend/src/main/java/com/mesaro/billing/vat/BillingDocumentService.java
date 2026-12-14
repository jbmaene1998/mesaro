package com.mesaro.billing.vat;

import com.mesaro.user.UserAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Issues Agasari invoices and credit notes. Numbers come from
 * {@link BillingNumberAllocator} in this transaction.
 * <p>
 * A failed renewal does not credit the invoice: the customer may still pay
 * during the grace window. A credit note is issued when that unpaid invoice
 * is still open and the subscription is cancelled, or when a paid invoice is
 * refunded. Voiding keeps the invoice number. Deleted drafts are not stored.
 * </p>
 */
@Service
public class BillingDocumentService {

    private static final Logger log = LoggerFactory.getLogger(BillingDocumentService.class);

    private final BillingDocumentRepository documents;
    private final BillingNumberAllocator allocator;
    private final VatQuoteCalculator calculator;
    private final BillingTaxProperties properties;

    public BillingDocumentService(BillingDocumentRepository documents,
                                  BillingNumberAllocator allocator,
                                  VatQuoteCalculator calculator,
                                  BillingTaxProperties properties) {
        this.documents = documents;
        this.allocator = allocator;
        this.calculator = calculator;
        this.properties = properties;
    }

    /**
     * Deleted Stripe drafts never become a row, so they do not take a number.
     */
    public void ignoreDeletedDraft(String stripeInvoiceId) {
        log.info("Stripe invoice draft {} deleted; no Agasari number allocated", stripeInvoiceId);
    }

    @Transactional
    public BillingDocument issueSubscriptionInvoice(UserAccount owner, String stripeInvoiceId, int quantity) {
        if (stripeInvoiceId == null || stripeInvoiceId.isBlank()) {
            throw new IllegalArgumentException("stripeInvoiceId is required");
        }
        Optional<BillingDocument> existing = documents.findBySeriesAndStripeInvoiceId(
                BillingDocumentSeries.INVOICE, stripeInvoiceId);
        if (existing.isPresent()) {
            return existing.get();
        }
        int safeQuantity = Math.max(1, quantity);
        VatQuote quote = calculator.quote(
                owner.getBillingCountry(),
                owner.getBillingPostalCode(),
                owner.getVatValidationStatus(),
                safeQuantity
        );
        return insertInvoice(owner, stripeInvoiceId, safeQuantity, quote);
    }

    /**
     * Records the renewal invoice if Stripe has finalised it, and does not credit it.
     * Crediting an unpaid renewal waits until cancellation (gestor has not confirmed voiding).
     */
    @Transactional
    public BillingDocument recordFailedRenewal(UserAccount owner, String stripeInvoiceId, int quantity) {
        BillingDocument invoice = issueSubscriptionInvoice(owner, stripeInvoiceId, quantity);
        log.info("Failed renewal invoice {} stays open (no credit note) for owner {}",
                invoice.getDocumentNumber(), owner.getId());
        return invoice;
    }

    @Transactional
    public void markPaid(String stripeInvoiceId) {
        documents.findBySeriesAndStripeInvoiceId(BillingDocumentSeries.INVOICE, stripeInvoiceId)
                .ifPresent(document -> {
                    document.setPaid(true);
                    documents.save(document);
                });
    }

    /**
     * Voided invoices keep their number. If the void arrives before we issued,
     * the number is allocated and the row is stored as voided.
     */
    @Transactional
    public BillingDocument markVoided(UserAccount owner, String stripeInvoiceId, int quantity) {
        BillingDocument invoice = issueSubscriptionInvoice(owner, stripeInvoiceId, quantity);
        invoice.setStatus(BillingDocumentStatus.VOIDED);
        return documents.save(invoice);
    }

    @Transactional
    public BillingDocument creditRefund(String stripeInvoiceId, int refundedGrossCents, String idempotencyKey) {
        BillingDocument invoice = documents.findBySeriesAndStripeInvoiceId(
                BillingDocumentSeries.INVOICE, stripeInvoiceId).orElse(null);
        if (invoice == null) {
            log.warn("Refund for unknown Stripe invoice {}; no credit note", stripeInvoiceId);
            return null;
        }
        if (invoice.getStatus() == BillingDocumentStatus.VOIDED) {
            log.info("Stripe invoice {} is voided; refund does not create a second credit note", stripeInvoiceId);
            return null;
        }
        return creditRemainder(invoice, refundedGrossCents, idempotencyKey);
    }

    /**
     * Credit notes for issued, unpaid invoices when the subscription is cancelled.
     */
    @Transactional
    public int creditUnpaidOnCancellation(Long userId) {
        List<BillingDocument> unpaid = documents.findByUserIdAndSeriesAndStatusAndPaidFalse(
                userId, BillingDocumentSeries.INVOICE, BillingDocumentStatus.ISSUED);
        int created = 0;
        for (BillingDocument invoice : unpaid) {
            BillingDocument note = creditRemainder(
                    invoice,
                    invoice.getGrossCents(),
                    "cancel-" + invoice.getId()
            );
            if (note != null) {
                created++;
            }
        }
        return created;
    }

    private BillingDocument creditRemainder(BillingDocument invoice, int targetCreditedGross, String idempotencyKey) {
        int already = documents.sumCreditGross(invoice.getId());
        int delta = targetCreditedGross - already;
        if (delta <= 0) {
            return null;
        }
        CreditNoteAmounts amounts = CreditNoteAmounts.forRefund(
                invoice.getNetCents(), invoice.getVatCents(), invoice.getGrossCents(), delta);
        long sequence = allocator.next(BillingDocumentSeries.CREDIT_NOTE);
        BillingDocument note = newDocument(
                BillingDocumentSeries.CREDIT_NOTE,
                sequence,
                invoice.getUserId(),
                invoice.getQuantity()
        );
        note.setStripeCreditNoteId(idempotencyKey);
        note.setCorrectsDocumentId(invoice.getId());
        note.setCustomerLegalName(invoice.getCustomerLegalName());
        note.setCustomerCountry(invoice.getCustomerCountry());
        note.setCustomerAddress(invoice.getCustomerAddress());
        note.setCustomerVatNumber(invoice.getCustomerVatNumber());
        note.setDescription("Credit note for " + invoice.getDocumentNumber());
        note.setNetCents(amounts.netCents());
        note.setVatCents(amounts.vatCents());
        note.setGrossCents(amounts.grossCents());
        note.setVatRateBps(invoice.getVatRateBps());
        note.setTaxTreatment(invoice.getTaxTreatment());
        note.setReverseChargeMention(invoice.getReverseChargeMention());
        note.setStatus(BillingDocumentStatus.ISSUED);
        note.setPaid(false);
        return documents.save(note);
    }

    private BillingDocument insertInvoice(UserAccount owner, String stripeInvoiceId, int quantity, VatQuote quote) {
        long sequence = allocator.next(BillingDocumentSeries.INVOICE);
        BillingDocument document = newDocument(BillingDocumentSeries.INVOICE, sequence, owner.getId(), quantity);
        document.setStripeInvoiceId(stripeInvoiceId);
        document.setCustomerLegalName(firstNonBlank(owner.getBillingLegalName(), owner.getFullName(), owner.getEmail(), "Customer"));
        document.setCustomerCountry(firstNonBlank(EuVatTerritory.normalizeCountry(owner.getBillingCountry()), "ES"));
        document.setCustomerAddress(customerAddress(owner));
        document.setCustomerVatNumber(blankToNull(owner.getVatNumber()));
        document.setDescription(VatQuoteCalculator.SERVICE_DESCRIPTION);
        document.setNetCents(quote.netCents());
        document.setVatCents(quote.vatCents());
        document.setGrossCents(quote.grossCents());
        document.setVatRateBps(quote.vatRateBps());
        document.setTaxTreatment(quote.treatment());
        document.setReverseChargeMention(quote.legalMention());
        document.setStatus(BillingDocumentStatus.ISSUED);
        document.setPaid(false);
        return documents.save(document);
    }

    private BillingDocument newDocument(BillingDocumentSeries series, long sequence, Long userId, int quantity) {
        BillingTaxProperties.Seller seller = properties.getSeller();
        BillingDocument document = new BillingDocument();
        document.setSeries(series);
        document.setSequenceNumber(sequence);
        document.setDocumentNumber(BillingNumberAllocator.format(series, sequence));
        document.setUserId(userId);
        document.setIssuedAt(Instant.now());
        document.setCreatedAt(Instant.now());
        document.setSellerLegalName(seller.getLegalName());
        document.setSellerNif(seller.getNif());
        document.setSellerAddress(seller.addressBlock());
        document.setCurrency("EUR");
        document.setQuantity(quantity);
        return document;
    }

    private static String customerAddress(UserAccount owner) {
        String line = owner.getBillingAddressLine();
        String postal = owner.getBillingPostalCode();
        String city = owner.getBillingCity();
        String country = owner.getBillingCountry();
        if (line == null || line.isBlank()) {
            return "Not provided";
        }
        return line + ", " + (postal == null ? "" : postal) + " " + (city == null ? "" : city)
                + ", " + (country == null ? "" : country);
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "Customer";
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
