package net.bugleplanet.backend.dto;

import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;

import java.time.Instant;

// A row of the administrator's user table. No password hash, no Google id.
public record AdminUserResponse(
        Long id,
        String email,
        String nickname,
        String fullName,
        Role role,
        boolean enabled,
        Instant createdAt) {
    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(user.getId(), user.getEmail(), user.getNickname(), user.getFullName(),
                user.getRole(), user.isEnabled(), user.getCreatedAt());
    }
}
