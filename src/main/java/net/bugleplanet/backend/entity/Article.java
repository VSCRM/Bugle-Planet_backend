package net.bugleplanet.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "articles")
@Getter
@Setter
@NoArgsConstructor
public class Article {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id")
    private User author;

    @Column(name = "image_url")
    private String imageUrl;

    // An uploaded picture; when it is null the image_url above (a picture elsewhere on the web) is shown
    @Column(name = "image_id")
    private Long imageId;

    @Column(name = "image_credit")
    private String imageCredit;

    @Column(name = "source_name")
    private String sourceName;

    @Column(name = "source_url")
    private String sourceUrl;

    @Column(nullable = false)
    private boolean featured;

    @Column(nullable = false)
    private long views;

    @Column(name = "published_at", nullable = false)
    private Instant publishedAt = Instant.now();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @OneToMany(mappedBy = "article", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ArticleTranslation> translations = new ArrayList<>();

    public ArticleTranslation addTranslation(String locale, String title, String excerpt, String content,
                                             String authorName) {
        ArticleTranslation translation = new ArticleTranslation();
        translation.setId(new ArticleTranslationId(null, locale));
        translation.setArticle(this);
        translation.setTitle(title);
        translation.setExcerpt(excerpt);
        translation.setContent(content);
        translation.setAuthorName(authorName);
        translations.add(translation);
        return translation;
    }

    // The requested language, else Ukrainian, else whatever exists (a journalist may write in one language only)
    public ArticleTranslation translationFor(String locale) {
        ArticleTranslation fallback = null;
        for (ArticleTranslation translation : translations) {
            String code = translation.getId().getLocale();
            if (code.equals(locale))
                return translation;
            if (fallback == null || "uk".equals(code))
                fallback = translation;
        }
        return fallback;
    }
}
