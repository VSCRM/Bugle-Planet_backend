package net.bugleplanet.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import net.bugleplanet.backend.security.ValidPassword;

public record ResetPasswordRequest(
        @NotBlank(message = "Email is required") @Email(message = "Email is invalid")
        @Size(max = 254, message = "Email is too long") String email,
        @NotBlank(message = "Code is required") @Pattern(regexp = "^\\d{6}$", message = "The code has 6 digits")
        String code,
        @NotBlank(message = "Password is required") @ValidPassword String password) {}
