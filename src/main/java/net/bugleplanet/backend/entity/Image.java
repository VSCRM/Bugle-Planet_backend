package net.bugleplanet.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "images")
@Getter
@Setter
@NoArgsConstructor
public class Image {
    public static final String KIND_ARTICLE = "article";
    public static final String KIND_AVATAR = "avatar";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Plain id, not a relation: the picture does not need the user loaded
    @Column(name = "owner_id")
    private Long ownerId;

    @Column(nullable = false)
    private String kind;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private int sizeBytes;

    // bytea, not a large object: the picture is read and written whole. null = the bytes are in the object
    // storage (IMAGE_STORAGE=cloudinary), see ImageStorage.
    @JdbcTypeCode(SqlTypes.VARBINARY)
    private byte[] data;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
