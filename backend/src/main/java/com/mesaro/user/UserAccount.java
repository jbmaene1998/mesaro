package com.mesaro.user;

import com.mesaro.billing.SubscriptionStatus;
import com.mesaro.billing.vat.VatValidationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "user_account")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "full_name", length = 120)
    private String fullName;

    @Column(length = 30)
    private String phone;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(nullable = false)
    private boolean enabled = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserAccountStatus status = UserAccountStatus.ACTIVE;

    @Column(name = "max_restaurants", nullable = false)
    private int maxRestaurants = 1;

    @Column(name = "stripe_customer_id", length = 100, unique = true)
    private String stripeCustomerId;

    @Column(name = "stripe_subscription_id", length = 100, unique = true)
    private String stripeSubscriptionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_status", nullable = false, length = 30)
    private SubscriptionStatus billingStatus = SubscriptionStatus.TRIALING;

    @Column(name = "trial_ends_at")
    private Instant trialEndsAt;

    /** First invoice payment failure while subscription is billable; drives PAST_DUE grace. */
    @Column(name = "past_due_since")
    private Instant pastDueSince;

    @Column(name = "billing_country", length = 2)
    private String billingCountry;

    @Column(name = "billing_legal_name", length = 200)
    private String billingLegalName;

    @Column(name = "billing_address_line", length = 200)
    private String billingAddressLine;

    @Column(name = "billing_city", length = 120)
    private String billingCity;

    @Column(name = "billing_postal_code", length = 20)
    private String billingPostalCode;

    @Column(name = "vat_number", length = 32)
    private String vatNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "vat_validation_status", nullable = false, length = 20)
    private VatValidationStatus vatValidationStatus = VatValidationStatus.NONE;

    /**
     * When billing status is CANCELED, platform access continues until this instant
     * (the end of the Stripe period already paid for). Null means no leftover paid period.
     */
    @Column(name = "billing_access_until")
    private Instant billingAccessUntil;

    @Column(name = "deleted_at_utc")
    private Instant deletedAtUtc;

    @Column(name = "created_at_utc", nullable = false, updatable = false)
    private Instant createdAtUtc;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    protected UserAccount() {
    }

    public UserAccount(String email, String passwordHash) {
        this.email = email;
        this.passwordHash = passwordHash;
        // System-created rows (tests, seeds via JPA) stay usable.
        // Registration and new staff accounts clear this before save.
        this.emailVerifiedAt = Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (createdAtUtc == null) {
            this.createdAtUtc = Instant.now();
        }
        if (trialEndsAt == null) {
            this.trialEndsAt = Instant.now().plus(14, java.time.temporal.ChronoUnit.DAYS);
        }
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public UserAccountStatus getStatus() {
        return status;
    }

    public void setStatus(UserAccountStatus status) {
        this.status = status;
    }

    public Instant getDeletedAtUtc() {
        return deletedAtUtc;
    }

    public void setDeletedAtUtc(Instant deletedAtUtc) {
        this.deletedAtUtc = deletedAtUtc;
    }

    public Instant getCreatedAtUtc() {
        return createdAtUtc;
    }

    public Instant getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    public void markEmailVerified(Instant when) {
        this.emailVerifiedAt = when;
    }

    public void markEmailUnverified() {
        this.emailVerifiedAt = null;
    }

    public int getMaxRestaurants() {
        return maxRestaurants;
    }

    public void setMaxRestaurants(int maxRestaurants) {
        this.maxRestaurants = maxRestaurants;
    }

    public String getStripeCustomerId() {
        return stripeCustomerId;
    }

    public void setStripeCustomerId(String stripeCustomerId) {
        this.stripeCustomerId = stripeCustomerId;
    }

    public String getStripeSubscriptionId() {
        return stripeSubscriptionId;
    }

    public void setStripeSubscriptionId(String stripeSubscriptionId) {
        this.stripeSubscriptionId = stripeSubscriptionId;
    }

    public SubscriptionStatus getBillingStatus() {
        return billingStatus;
    }

    public void setBillingStatus(SubscriptionStatus billingStatus) {
        this.billingStatus = billingStatus;
    }

    public Instant getTrialEndsAt() {
        return trialEndsAt;
    }

    public void setTrialEndsAt(Instant trialEndsAt) {
        this.trialEndsAt = trialEndsAt;
    }

    public Instant getPastDueSince() {
        return pastDueSince;
    }

    public void setPastDueSince(Instant pastDueSince) {
        this.pastDueSince = pastDueSince;
    }

    public Instant getBillingAccessUntil() {
        return billingAccessUntil;
    }

    public void setBillingAccessUntil(Instant billingAccessUntil) {
        this.billingAccessUntil = billingAccessUntil;
    }

    public String getBillingCountry() {
        return billingCountry;
    }

    public void setBillingCountry(String billingCountry) {
        this.billingCountry = billingCountry;
    }

    public String getBillingLegalName() {
        return billingLegalName;
    }

    public void setBillingLegalName(String billingLegalName) {
        this.billingLegalName = billingLegalName;
    }

    public String getBillingAddressLine() {
        return billingAddressLine;
    }

    public void setBillingAddressLine(String billingAddressLine) {
        this.billingAddressLine = billingAddressLine;
    }

    public String getBillingCity() {
        return billingCity;
    }

    public void setBillingCity(String billingCity) {
        this.billingCity = billingCity;
    }

    public String getBillingPostalCode() {
        return billingPostalCode;
    }

    public void setBillingPostalCode(String billingPostalCode) {
        this.billingPostalCode = billingPostalCode;
    }

    public String getVatNumber() {
        return vatNumber;
    }

    public void setVatNumber(String vatNumber) {
        this.vatNumber = vatNumber;
    }

    public VatValidationStatus getVatValidationStatus() {
        return vatValidationStatus == null ? VatValidationStatus.NONE : vatValidationStatus;
    }

    public void setVatValidationStatus(VatValidationStatus vatValidationStatus) {
        this.vatValidationStatus = vatValidationStatus == null ? VatValidationStatus.NONE : vatValidationStatus;
    }

}
