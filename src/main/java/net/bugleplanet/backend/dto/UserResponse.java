package net.bugleplanet.backend.dto;

import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;

// What the frontend's User object holds. The password hash never leaves the server: only hasPassword is shown
public record UserResponse(Long id, String username, String nickname, String fullName, boolean hasPassword, Role role) {
    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getNickname(), user.getFullName(),
                user.getPasswordHash() != null, user.getRole());
    }
}
