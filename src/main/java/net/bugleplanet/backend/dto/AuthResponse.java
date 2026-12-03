package net.bugleplanet.backend.dto;

// Response of register, login and reset-password: the JWT plus the user. "success" is part of the frontend contract
public record AuthResponse(boolean success, String token, UserResponse user) {
    public static AuthResponse of(String token, UserResponse user) {
        return new AuthResponse(true, token, user);
    }
}
