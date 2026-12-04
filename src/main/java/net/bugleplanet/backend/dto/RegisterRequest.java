package net.bugleplanet.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import net.bugleplanet.backend.security.ValidPassword;

// No role field on purpose: every self-registered account is a USER
public record RegisterRequest(
        @NotBlank(message = "Email is required") @Email(message = "Email is invalid")
        @Size(max = 254, message = "Email is too long") String email,
        @NotBlank(message = "Password is required") @ValidPassword String password,
        // Optional: when missing, the part of the email before "@" is used
        @Size(min = 2, max = 32, message = "Nickname must be 2-32 characters")
        @Pattern(regexp = "^[^<>]*$", message = "Nickname must not contain < or >") String nickname) {}
