package net.bugleplanet.backend.security;

import java.io.FileWriter;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;

// Run once: writes a random 256-bit secret to JWT.env (git-ignored)
public class SecretGenerator {
    public static void main(String[] args) {
        byte[] randomBytes = new byte[32];
        new SecureRandom().nextBytes(randomBytes);
        String secret = Base64.getEncoder().encodeToString(randomBytes);

        try (FileWriter writer = new FileWriter("JWT.env", false)) {
            writer.write("JWT_SECRET=" + secret);
            System.out.println("JWT secret saved to JWT.env");
        } catch (IOException e) {
            System.out.println("Failed to write JWT.env: " + e);
        }
    }
}
