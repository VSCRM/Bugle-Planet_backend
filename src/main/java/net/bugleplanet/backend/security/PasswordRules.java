package net.bugleplanet.backend.security;

import java.util.regex.Pattern;

// The password rules of the frontend (utils/validation.ts): 8-72 characters (72 is the BCrypt limit),
// Latin letters, digits and symbols without spaces, at least one uppercase letter, one lowercase letter and one digit
public final class PasswordRules {
    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 72;
    public static final String MESSAGE = "Password needs 8-72 Latin characters without spaces, with an uppercase letter, a lowercase letter and a digit";

    private static final Pattern VALID = Pattern.compile("^(?=.*[A-Z])(?=.*[a-z])(?=.*\\d)[\\x21-\\x7E]{8,72}$");

    private PasswordRules() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static boolean isValid(String password) {
        return password != null && VALID.matcher(password).matches();
    }
}
