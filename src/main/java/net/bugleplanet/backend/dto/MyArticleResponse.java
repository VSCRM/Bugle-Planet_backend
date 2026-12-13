package net.bugleplanet.backend.dto;

import net.bugleplanet.backend.entity.Article;

import java.time.Instant;

// One row of the "My news" table
public record MyArticleResponse(Long id, String title, String category, Instant publishedAt, long views) {
    public static MyArticleResponse of(Article article, String locale) {
        return new MyArticleResponse(
                article.getId(),
                article.translationFor(locale).getTitle(),
                article.getCategory().nameFor(locale),
                article.getPublishedAt(),
                article.getViews());
    }
}
