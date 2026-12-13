package net.bugleplanet.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String email;

    // BCrypt hash - null for accounts that only sign in with Google
    @Column(name = "password_hash")
    private String passwordHash;

    @Column(nullable = false)
    private String nickname;

    @Column(name = "full_name")
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role = Role.USER;

    // false = blocked by an administrator
    @Column(nullable = false)
    private boolean enabled = true;

    // Stable Google account identifier (the "sub" claim); null for password-only accounts
    @Column(name = "google_id")
    private String googleId;

    // Profile photo: id of an uploaded picture, null = none
    @Column(name = "avatar_image_id")
    private Long avatarImageId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
