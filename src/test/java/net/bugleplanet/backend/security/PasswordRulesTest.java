package net.bugleplanet.backend.security;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordRulesTest {
    @ParameterizedTest
    @ValueSource(strings = {"Passw0rd", "Abcdef1!", "Zz9~Zz9~Zz9~"})
    void acceptsStrongPasswords(String password) {
        assertThat(PasswordRules.isValid(password)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Short1A", "password1", "PASSWORD1", "Password", "Pass word1", "Пароль123A", ""})
    void rejectsWeakPasswords(String password) {
        assertThat(PasswordRules.isValid(password)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(ints = {72, 73})
    void limitsTheLengthToWhatBCryptReads(int length) {
        String password = "Aa1" + "x".repeat(length - 3);

        assertThat(PasswordRules.isValid(password)).isEqualTo(length <= 72);
    }

    @org.junit.jupiter.api.Test
    void nullIsNotValid() {
        assertThat(PasswordRules.isValid(null)).isFalse();
    }
}
