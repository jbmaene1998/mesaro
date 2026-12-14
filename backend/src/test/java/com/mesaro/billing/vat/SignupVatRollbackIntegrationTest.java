package com.mesaro.billing.vat;

import com.mesaro.auth.AuthService;
import com.mesaro.auth.RegisterRequest;
import com.mesaro.integration.IntegrationTestBase;
import com.mesaro.user.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

/**
 * Signup and the VAT evidence write share one transaction.
 * VIES is not called: the test profile does not require a VAT number, and the
 * evidence write is forced to fail before any external check.
 */
@SpringBootTest
@ActiveProfiles("test")
class SignupVatRollbackIntegrationTest extends IntegrationTestBase {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @MockitoSpyBean
    private VatProfileService vatProfileService;

    @Test
    void recordSignupFailure_rollsBackTheNewAccount() {
        String email = "rollback-" + System.nanoTime() + "@example.com";
        doThrow(new IllegalStateException("VAT evidence write failed"))
                .when(vatProfileService).recordSignup(any(), any());

        assertThatThrownBy(() -> authService.register(new RegisterRequest(
                email,
                "secret123",
                "Rollback Owner",
                null,
                null,
                null
        ))).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("VAT evidence write failed");

        assertThat(userAccountRepository.findByEmailIgnoreCase(email)).isEmpty();
        assertThat(userAccountRepository.existsByEmailIgnoreCase(email)).isFalse();
    }
}
