package net.bugleplanet.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// The password is only checked for presence: the stored hash decides, so an old password with other rules still works
public record LoginRequest(
        @NotBlank(message = "Email is required") @Size(max = 254) String email,
        @NotBlank(message = "Password is required") @Size(max = 200) String password) {}
