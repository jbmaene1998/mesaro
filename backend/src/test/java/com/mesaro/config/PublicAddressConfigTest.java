package com.mesaro.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class PublicAddressConfigTest {

    @Test
    void defaultsUsePlaceholderDomainNotMesaro() {
        AppProperties props = new AppProperties();

        assertThat(props.getMarketingUrl()).isEqualTo("https://www.example.test");
        assertThat(props.getEmail().getFromAddress()).isEqualTo("noreply@example.test");
        assertThat(props.getEmail().getSupportAddress()).isEqualTo("support@example.test");
        assertThat(props.getEmail().fromDomain()).isEqualTo("example.test");
        assertThat(props.getMarketingUrl()).doesNotContain("mesaro.com").doesNotContain("mesaro.app");
        assertThat(props.getEmail().getFromAddress()).doesNotContain("mesaro.com").doesNotContain("mesaro.app");
        assertThat(props.getEmail().getSupportAddress()).doesNotContain("mesaro.com").doesNotContain("mesaro.app");
        assertThat(props.getProductName()).isEqualTo("Agasari");
        assertThat(props.getEmail().getFromName()).isEqualTo("Agasari");
        assertThat(AppProperties.applyProductName("Welcome to Agasari", "Northstar")).isEqualTo("Welcome to Northstar");
        assertThat(AppProperties.applyProductName("Welcome to Mesaro", "Northstar")).isEqualTo("Welcome to Northstar");
        assertThat(AppProperties.applyProductName("Welcome to {productName}", "Northstar")).isEqualTo("Welcome to Northstar");
        assertThat(AppProperties.applyProductName("Welcome to Agasari", "Super Agasari")).isEqualTo("Welcome to Super Agasari");
    }

    @Test
    void fromDomainReadsHostFromSenderAddress() {
        assertThat(AppProperties.Email.domainOf("noreply@calendar.example.test")).isEqualTo("calendar.example.test");
        assertThat(AppProperties.Email.domainOf("not-an-email")).isEqualTo("example.test");
    }

    @Test
    void applicationYmlPlaceholdersDoNotNameMesaroDomains() throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/application.yml")) {
            assertThat(in).isNotNull();
            String yml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertThat(yml).contains("noreply@example.test");
            assertThat(yml).contains("support@example.test");
            assertThat(yml).contains("https://www.example.test");
            assertThat(yml).contains("${MARKETING_URL:");
            assertThat(yml).contains("${PRODUCT_NAME:Agasari}");
            assertThat(yml).doesNotContain("mesaro.com");
            assertThat(yml).doesNotContain("mesaro.app");
        }
    }
}
