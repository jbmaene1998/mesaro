package com.mesaro.support;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SupportRequest(
        @NotBlank(message = "Subject is required")
        @Size(max = 160, message = "Subject must not exceed 160 characters")
        String subject,

        @NotNull(message = "Category is required")
        SupportCategory category,

        @NotBlank(message = "Message is required")
        @Size(max = 4000, message = "Message must not exceed 4000 characters")
        String message
) {
}
