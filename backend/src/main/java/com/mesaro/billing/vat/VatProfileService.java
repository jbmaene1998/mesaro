package com.mesaro.billing.vat;

import com.mesaro.common.ErrorCode;
import com.mesaro.common.exception.ApiException;
import com.mesaro.common.exception.ValidationException;
import com.mesaro.user.UserAccount;
import com.mesaro.user.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Validates a business tax id before signup and stores only the number, country,
 * result and timestamp. A VIES outage rejects signup and writes nothing.
 */
@Service
public class VatProfileService {

    private final UserAccountRepository users;
    private final VatCheckEvidenceRepository evidence;
    private final ViesClient viesClient;
    private final VatQuoteCalculator calculator;
    private final BillingTaxProperties properties;

    public VatProfileService(UserAccountRepository users,
                             VatCheckEvidenceRepository evidence,
                             ViesClient viesClient,
                             VatQuoteCalculator calculator,
                             BillingTaxProperties properties) {
        this.users = users;
        this.evidence = evidence;
        this.viesClient = viesClient;
        this.calculator = calculator;
        this.properties = properties;
    }

    public OwnerTaxProfileResponse view(UserAccount owner) {
        return toResponse(owner);
    }

    @Transactional
    public OwnerTaxProfileResponse update(UserAccount owner, OwnerTaxProfileRequest request) {
        return save(owner, request, true);
    }

    /**
     * Checks the tax id without writing. When {@code REQUIRE_EU_VAT_NUMBER} is on,
     * Belgium, the Netherlands, Luxembourg, France and every other EU country outside
     * Spain need a VIES-valid number. Spain needs a NIF/CIF checksum and is not sent to VIES.
     * VIES downtime throws and the caller must not create an account.
     */
    public SignupTaxCheck evaluateSignup(String countryRaw, String vatRaw) {
        if (!properties.isRequireEuVatNumber()) {
            return SignupTaxCheck.notRequired();
        }
        return evaluateRequired(countryRaw, vatRaw);
    }

    /**
     * Writes the successful check in the caller's transaction.
     * {@code REQUIRED} joins {@link com.mesaro.auth.AuthService#register}, so a failure
     * rolls back the new account and this evidence row together.
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRED)
    public void recordSignup(UserAccount owner, SignupTaxCheck check) {
        if (check == null || !check.required()) {
            return;
        }
        owner.setBillingCountry(check.country());
        if (isBlank(owner.getBillingLegalName()) && !isBlank(owner.getFullName())) {
            owner.setBillingLegalName(owner.getFullName());
        }
        owner.setVatNumber(check.vatNumber());
        owner.setVatValidationStatus(VatValidationStatus.VALID);
        users.save(owner);
        evidence.save(new VatCheckEvidence(
                owner.getId(),
                check.vatNumber(),
                check.country(),
                ViesOutcome.VALID,
                Instant.now()
        ));
    }

    public StripeTaxInstruction requireForCheckout(UserAccount owner) {
        if (!isComplete(owner)) {
            throw new ValidationException(
                    "Add the billing country, legal name, and address before subscribing.",
                    "billingCountry");
        }
        if (properties.isRequireEuVatNumber()
                && owner.getVatValidationStatus() != VatValidationStatus.VALID) {
            throw vatInvalid("A validated VAT number or Spanish NIF/CIF is required before subscribing.");
        }
        return StripeTaxMapper.toInstruction(owner, quote(owner), properties.getSeller());
    }

    /**
     * Re-checks an EU VAT number before a renewal. A VIES outage does not write a row
     * and does not change a number that already validated.
     */
    @Transactional
    public StripeTaxInstruction recheck(UserAccount owner) {
        if (EuVatTerritory.reverseChargeCandidate(owner.getBillingCountry(), owner.getBillingPostalCode())
                && !isBlank(owner.getVatNumber())) {
            VatNumberParser.ParsedVat parsed = VatNumberParser.parse(owner.getVatNumber(), owner.getBillingCountry());
            if (VatNumberParser.prefixMatchesBillingCountry(parsed, owner.getBillingCountry())) {
                ViesCheckResult result = viesClient.check(parsed.viesCountryCode(), parsed.nationalNumber());
                if (result.outcome() != ViesOutcome.UNAVAILABLE) {
                    storeResult(owner, parsed.stored(), result.outcome());
                    users.save(owner);
                }
            }
        }
        return StripeTaxMapper.toInstruction(owner, quote(owner), properties.getSeller());
    }

    private OwnerTaxProfileResponse save(UserAccount owner, OwnerTaxProfileRequest request, boolean requireAddress) {
        String country = EuVatTerritory.normalizeCountry(request.country());
        if (country == null || country.length() != 2 || !isLetters(country)) {
            throw new ValidationException("Enter a two-letter country code", "country");
        }
        if (requireAddress) {
            requireText(request.legalName(), "legalName", "Legal name is required");
            requireText(request.addressLine(), "addressLine", "Address is required");
            requireText(request.city(), "city", "City is required");
            requireText(request.postalCode(), "postalCode", "Postal code is required");
        }
        SignupTaxCheck check = properties.isRequireEuVatNumber()
                ? evaluateRequired(country, request.vatNumber())
                : SignupTaxCheck.notRequired();
        owner.setBillingCountry(country);
        if (!isBlank(request.legalName())) {
            owner.setBillingLegalName(request.legalName().trim());
        }
        owner.setBillingAddressLine(trimToNull(request.addressLine()));
        owner.setBillingCity(trimToNull(request.city()));
        owner.setBillingPostalCode(trimToNull(request.postalCode()));
        if (check.required()) {
            owner.setVatNumber(check.vatNumber());
            owner.setVatValidationStatus(VatValidationStatus.VALID);
            users.save(owner);
            evidence.save(new VatCheckEvidence(
                    owner.getId(), check.vatNumber(), check.country(), ViesOutcome.VALID, Instant.now()));
        } else {
            owner.setVatNumber(trimToNull(request.vatNumber()));
            owner.setVatValidationStatus(VatValidationStatus.NONE);
            users.save(owner);
        }
        return toResponse(owner);
    }

    private SignupTaxCheck evaluateRequired(String countryRaw, String vatRaw) {
        String country = EuVatTerritory.normalizeCountry(countryRaw);
        if (country == null || country.length() != 2 || !isLetters(country)) {
            throw new ValidationException("Enter a two-letter country code", "billingCountry");
        }
        if (isBlank(vatRaw)) {
            throw vatInvalid("A VAT number is required");
        }
        VatNumberParser.ParsedVat parsed = VatNumberParser.parse(vatRaw, country);
        if (parsed.nationalNumber().isBlank() || parsed.stored().length() > 32
                || !VatNumberParser.prefixMatchesBillingCountry(parsed, country)) {
            throw vatInvalid("Enter a VAT number for the selected country");
        }
        if ("ES".equals(country)) {
            if (!SpanishTaxId.isValid(parsed.nationalNumber())) {
                throw vatInvalid("Enter a Spanish NIF or CIF with a valid checksum");
            }
            return new SignupTaxCheck(true, "ES", parsed.stored(), ViesOutcome.VALID);
        }
        if (!EuVatTerritory.isEuMember(country)) {
            throw vatInvalid("Signup requires an EU VAT number or a Spanish NIF/CIF");
        }
        ViesCheckResult result = viesClient.check(parsed.viesCountryCode(), parsed.nationalNumber());
        if (result.outcome() == ViesOutcome.UNAVAILABLE) {
            throw new ApiException(
                    ErrorCode.VIES_UNAVAILABLE,
                    "VAT check service unavailable, please try again in a few minutes",
                    HttpStatus.BAD_REQUEST,
                    "vatNumber");
        }
        if (result.outcome() != ViesOutcome.VALID) {
            throw vatInvalid("This VAT number was not confirmed");
        }
        return new SignupTaxCheck(true, country, parsed.stored(), ViesOutcome.VALID);
    }

    private void storeResult(UserAccount owner, String vatNumber, ViesOutcome result) {
        owner.setVatNumber(vatNumber);
        owner.setVatValidationStatus(result == ViesOutcome.VALID
                ? VatValidationStatus.VALID
                : VatValidationStatus.INVALID);
        evidence.save(new VatCheckEvidence(
                owner.getId(),
                vatNumber,
                EuVatTerritory.normalizeCountry(owner.getBillingCountry()),
                result,
                Instant.now()
        ));
    }

    private static ApiException vatInvalid(String message) {
        return new ApiException(ErrorCode.VAT_INVALID, message, HttpStatus.BAD_REQUEST, "vatNumber");
    }

    private OwnerTaxProfileResponse toResponse(UserAccount owner) {
        VatQuote quote = quote(owner);
        return new OwnerTaxProfileResponse(
                owner.getBillingCountry(),
                owner.getBillingLegalName(),
                owner.getBillingAddressLine(),
                owner.getBillingCity(),
                owner.getBillingPostalCode(),
                owner.getVatNumber(),
                owner.getVatValidationStatus(),
                quote.treatment(),
                quote.priceIncludesVat(),
                quote.netCents(),
                quote.vatCents(),
                quote.grossCents(),
                quote.legalMention(),
                isComplete(owner),
                properties.isRequireEuVatNumber()
        );
    }

    private VatQuote quote(UserAccount owner) {
        return calculator.quote(
                owner.getBillingCountry(),
                owner.getBillingPostalCode(),
                owner.getVatValidationStatus(),
                1
        );
    }

    public static boolean isComplete(UserAccount owner) {
        return !isBlank(owner.getBillingCountry())
                && !isBlank(owner.getBillingLegalName())
                && !isBlank(owner.getBillingAddressLine())
                && !isBlank(owner.getBillingCity())
                && !isBlank(owner.getBillingPostalCode());
    }

    private static void requireText(String value, String field, String message) {
        if (isBlank(value)) {
            throw new ValidationException(message, field);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String trimToNull(String value) {
        if (isBlank(value)) {
            return null;
        }
        return value.trim();
    }

    private static boolean isLetters(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isLetter(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }
}
