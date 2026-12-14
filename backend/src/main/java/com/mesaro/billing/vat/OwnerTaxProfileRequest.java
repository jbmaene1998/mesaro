package com.mesaro.billing.vat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OwnerTaxProfileRequest(
        @NotBlank(message = "Country is required")
        @Size(min = 2, max = 2, message = "Country must be a two-letter code")
        String country,

        @NotBlank(message = "Legal name is required")
        @Size(max = 200)
        String legalName,

        @NotBlank(message = "Address is required")
        @Size(max = 200)
        String addressLine,

        @NotBlank(message = "City is required")
        @Size(max = 120)
        String city,

        @NotBlank(message = "Postal code is required")
        @Size(max = 20)
        String postalCode,

        @Size(max = 32)
        String vatNumber
) {
}
