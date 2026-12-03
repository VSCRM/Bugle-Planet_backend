package net.bugleplanet.backend.security;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ValidPasswordValidator implements ConstraintValidator<ValidPassword, String> {
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // null is left to @NotBlank / optional fields
        return value == null || PasswordRules.isValid(value);
    }
}
