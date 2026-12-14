package com.mesaro.billing.vat;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Used when {@code app.billing.vies-enabled=false} (the test profile).
 * Does not open a network connection.
 */
@Component
@ConditionalOnProperty(prefix = "app.billing", name = "vies-enabled", havingValue = "false")
public class DisabledViesClient implements ViesClient {

    @Override
    public ViesCheckResult check(String viesCountryCode, String nationalNumber) {
        return ViesCheckResult.unavailable();
    }
}
