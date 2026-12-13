package com.mesaro.user;

import com.mesaro.common.exception.ValidationException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VatNumberValidatorTest {

    @Test
    void acceptsSyntheticEuFormatsWithoutCallingAnExternalService() {
        assertThat(VatNumberValidator.requireValid("be 0123456749")).isEqualTo("BE0123456749");
        assertThat(VatNumberValidator.requireValid("NL123456789B01")).isEqualTo("NL123456789B01");
        assertThat(VatNumberValidator.requireValid("gr123456789")).isEqualTo("EL123456789");
    }

    @Test
    void rejectsMissingAndNonEuNumbers() {
        assertThat(VatNumberValidator.isValid(null)).isFalse();
        assertThat(VatNumberValidator.isValid("   ")).isFalse();
        assertThat(VatNumberValidator.isValid("US123456789")).isFalse();
        assertThatThrownBy(() -> VatNumberValidator.requireValid("BE12"))
                .isInstanceOf(ValidationException.class)
                .extracting("field")
                .isEqualTo("vatNumber");
    }
}
