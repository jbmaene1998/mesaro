package com.mesaro.billing.vat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "billing_document")
public class BillingDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BillingDocumentSeries series;

    @Column(name = "sequence_number", nullable = false)
    private long sequenceNumber;

    @Column(name = "document_number", nullable = false, length = 40)
    private String documentNumber;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "stripe_invoice_id", length = 100)
    private String stripeInvoiceId;

    @Column(name = "stripe_credit_note_id", length = 120)
    private String stripeCreditNoteId;

    @Column(name = "corrects_document_id")
    private Long correctsDocumentId;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "customer_legal_name", nullable = false, length = 200)
    private String customerLegalName;

    @Column(name = "customer_country", nullable = false, length = 2)
    private String customerCountry;

    @Column(name = "customer_address", nullable = false, length = 400)
    private String customerAddress;

    @Column(name = "customer_vat_number", length = 32)
    private String customerVatNumber;

    @Column(name = "seller_legal_name", nullable = false, length = 200)
    private String sellerLegalName;

    @Column(name = "seller_nif", nullable = false, length = 32)
    private String sellerNif;

    @Column(name = "seller_address", nullable = false, length = 400)
    private String sellerAddress;

    @Column(nullable = false, length = 400)
    private String description;

    @Column(nullable = false, length = 3)
    private String currency = "EUR";

    @Column(name = "net_cents", nullable = false)
    private int netCents;

    @Column(name = "vat_cents", nullable = false)
    private int vatCents;

    @Column(name = "gross_cents", nullable = false)
    private int grossCents;

    @Column(name = "vat_rate_bps", nullable = false)
    private int vatRateBps;

    @Enumerated(EnumType.STRING)
    @Column(name = "tax_treatment", nullable = false, length = 30)
    private TaxTreatment taxTreatment;

    @Column(name = "reverse_charge_mention", length = 300)
    private String reverseChargeMention;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BillingDocumentStatus status;

    @Column(nullable = false)
    private boolean paid;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected BillingDocument() {
    }

    public Long getId() {
        return id;
    }

    public BillingDocumentSeries getSeries() {
        return series;
    }

    public void setSeries(BillingDocumentSeries series) {
        this.series = series;
    }

    public long getSequenceNumber() {
        return sequenceNumber;
    }

    public void setSequenceNumber(long sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getStripeInvoiceId() {
        return stripeInvoiceId;
    }

    public void setStripeInvoiceId(String stripeInvoiceId) {
        this.stripeInvoiceId = stripeInvoiceId;
    }

    public String getStripeCreditNoteId() {
        return stripeCreditNoteId;
    }

    public void setStripeCreditNoteId(String stripeCreditNoteId) {
        this.stripeCreditNoteId = stripeCreditNoteId;
    }

    public Long getCorrectsDocumentId() {
        return correctsDocumentId;
    }

    public void setCorrectsDocumentId(Long correctsDocumentId) {
        this.correctsDocumentId = correctsDocumentId;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(Instant issuedAt) {
        this.issuedAt = issuedAt;
    }

    public String getCustomerLegalName() {
        return customerLegalName;
    }

    public void setCustomerLegalName(String customerLegalName) {
        this.customerLegalName = customerLegalName;
    }

    public String getCustomerCountry() {
        return customerCountry;
    }

    public void setCustomerCountry(String customerCountry) {
        this.customerCountry = customerCountry;
    }

    public String getCustomerAddress() {
        return customerAddress;
    }

    public void setCustomerAddress(String customerAddress) {
        this.customerAddress = customerAddress;
    }

    public String getCustomerVatNumber() {
        return customerVatNumber;
    }

    public void setCustomerVatNumber(String customerVatNumber) {
        this.customerVatNumber = customerVatNumber;
    }

    public String getSellerLegalName() {
        return sellerLegalName;
    }

    public void setSellerLegalName(String sellerLegalName) {
        this.sellerLegalName = sellerLegalName;
    }

    public String getSellerNif() {
        return sellerNif;
    }

    public void setSellerNif(String sellerNif) {
        this.sellerNif = sellerNif;
    }

    public String getSellerAddress() {
        return sellerAddress;
    }

    public void setSellerAddress(String sellerAddress) {
        this.sellerAddress = sellerAddress;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public int getNetCents() {
        return netCents;
    }

    public void setNetCents(int netCents) {
        this.netCents = netCents;
    }

    public int getVatCents() {
        return vatCents;
    }

    public void setVatCents(int vatCents) {
        this.vatCents = vatCents;
    }

    public int getGrossCents() {
        return grossCents;
    }

    public void setGrossCents(int grossCents) {
        this.grossCents = grossCents;
    }

    public int getVatRateBps() {
        return vatRateBps;
    }

    public void setVatRateBps(int vatRateBps) {
        this.vatRateBps = vatRateBps;
    }

    public TaxTreatment getTaxTreatment() {
        return taxTreatment;
    }

    public void setTaxTreatment(TaxTreatment taxTreatment) {
        this.taxTreatment = taxTreatment;
    }

    public String getReverseChargeMention() {
        return reverseChargeMention;
    }

    public void setReverseChargeMention(String reverseChargeMention) {
        this.reverseChargeMention = reverseChargeMention;
    }

    public BillingDocumentStatus getStatus() {
        return status;
    }

    public void setStatus(BillingDocumentStatus status) {
        this.status = status;
    }

    public boolean isPaid() {
        return paid;
    }

    public void setPaid(boolean paid) {
        this.paid = paid;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
