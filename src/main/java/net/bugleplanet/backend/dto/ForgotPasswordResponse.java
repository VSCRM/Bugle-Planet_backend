package net.bugleplanet.backend.dto;

// Identical for every email, known or not. "sent" only says whether this server delivers email at all.
// devCode is present only in development (app.mail.expose-dev-code=true)
public record ForgotPasswordResponse(boolean success, String email, boolean sent, String devCode) {}
