package net.bugleplanet.backend.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import net.bugleplanet.backend.security.ValidPassword;

// Every field is optional: only what is sent is changed. Email and role cannot be changed here.
public record UpdateProfileRequest(
        @Size(min = 2, max = 32, message = "Nickname must be 2-32 characters")
        @Pattern(regexp = "^[^<>]*$", message = "Nickname must not contain < or >") String nickname,
        // Journalist's full name, shown as the author of the news; an empty string clears it
        @Size(max = 120, message = "Full name is too long")
        @Pattern(regexp = "^[^<>]*$", message = "Full name must not contain < or >") String fullName,
        @ValidPassword String password,
        // Required to change an existing password; a Google-only account has none and creates its first one
        @Size(max = 200) String currentPassword,
        // Id of an uploaded picture; handled together with the images endpoint
        String avatarImageId) {}
