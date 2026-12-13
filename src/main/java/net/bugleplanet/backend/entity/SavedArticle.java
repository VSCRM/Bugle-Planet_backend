package net.bugleplanet.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

// Only the two ids: the user and the article are loaded when they are needed, and the database keeps the links valid
@Entity
@Table(name = "saved_articles")
@Getter
@Setter
@NoArgsConstructor
public class SavedArticle {
    @EmbeddedId
    private SavedArticleId id;

    @Column(name = "saved_at", nullable = false, updatable = false, insertable = false)
    private Instant savedAt;
}
