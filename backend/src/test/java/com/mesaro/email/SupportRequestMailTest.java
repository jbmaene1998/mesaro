package com.mesaro.email;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SupportRequestMailTest {

    @Test
    void bodyIncludesRestaurantAndVersionAndOmitsGuestFields() {
        String plain = SupportRequestMail.plainBody(
                "owner@example.com",
                "BOOKING",
                "Widget help",
                "The iframe stays blank.",
                42L,
                "0.0.1-SNAPSHOT"
        );

        assertThat(plain).contains("Restaurant id: 42");
        assertThat(plain).contains("App version: 0.0.1-SNAPSHOT");
        assertThat(plain).contains("Account email: owner@example.com");
        assertThat(plain).doesNotContain("Guest");
        assertThat(plain).doesNotContain("confirmation");
        assertThat(SupportRequestMail.subject("BOOKING", "Widget help"))
                .isEqualTo("Mesaro support [BOOKING] Widget help");
    }
}
