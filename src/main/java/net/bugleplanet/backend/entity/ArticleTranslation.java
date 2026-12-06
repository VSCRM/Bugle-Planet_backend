package net.bugleplanet.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "article_translations")
@Getter
@Setter
@NoArgsConstructor
public class ArticleTranslation {
    @EmbeddedId
    private ArticleTranslationId id;

    @MapsId("articleId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "article_id")
    private Article article;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String excerpt;

    @Column(columnDefinition = "text")
    private String content;

    @Column(name = "author_name")
    private String authorName;
}
