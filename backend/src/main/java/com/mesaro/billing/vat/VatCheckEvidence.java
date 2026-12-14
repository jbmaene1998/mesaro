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
@Table(name = "vat_check_evidence")
public class VatCheckEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "vat_number", nullable = false, length = 32)
    private String vatNumber;

    @Column(name = "country_code", nullable = false, length = 2)
    private String countryCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ViesOutcome result;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;

    protected VatCheckEvidence() {
    }

    public VatCheckEvidence(Long userId,
                            String vatNumber,
                            String countryCode,
                            ViesOutcome result,
                            Instant checkedAt) {
        this.userId = userId;
        this.vatNumber = vatNumber;
        this.countryCode = countryCode;
        this.result = result;
        this.checkedAt = checkedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getVatNumber() {
        return vatNumber;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public ViesOutcome getResult() {
        return result;
    }

    public Instant getCheckedAt() {
        return checkedAt;
    }
}
