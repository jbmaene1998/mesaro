package com.mesaro.billing.vat;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.Map;

/**
 * VIES REST check-vat-number. Any transport failure is {@link ViesOutcome#UNAVAILABLE}.
 * Tests use {@link DisabledViesClient} or a mock; this class is not called from tests.
 */
@Component
@ConditionalOnProperty(prefix = "app.billing", name = "vies-enabled", havingValue = "true", matchIfMissing = true)
public class RestViesClient implements ViesClient {

    private final RestClient restClient;

    @Autowired
    public RestViesClient(BillingTaxProperties properties) {
        this(buildClient(properties));
    }

    RestViesClient(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public ViesCheckResult check(String viesCountryCode, String nationalNumber) {
        try {
            ViesBody body = restClient.post()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "countryCode", viesCountryCode,
                            "vatNumber", nationalNumber
                    ))
                    .retrieve()
                    .body(ViesBody.class);
            if (body == null) {
                return ViesCheckResult.unavailable();
            }
            return ViesResponseMapper.map(200, body.valid(), body.userError(), body.requestIdentifier());
        } catch (RestClientResponseException ex) {
            return ViesResponseMapper.map(ex.getStatusCode().value(), null, null, null);
        } catch (ResourceAccessException ex) {
            return ViesCheckResult.unavailable();
        } catch (RuntimeException ex) {
            return ViesCheckResult.unavailable();
        }
    }

    private static RestClient buildClient(BillingTaxProperties properties) {
        org.springframework.http.client.SimpleClientHttpRequestFactory factory =
                new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder()
                .baseUrl(properties.getViesUrl())
                .requestFactory(factory)
                .build();
    }

    public record ViesBody(Boolean valid, String userError, String requestIdentifier) {
    }
}
