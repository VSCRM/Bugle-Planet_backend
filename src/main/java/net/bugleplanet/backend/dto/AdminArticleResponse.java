package net.bugleplanet.backend.dto;

import java.time.Instant;

// A row of the moderation list: every published news item
public record AdminArticleResponse(
        Long id,
        String title,
        String category,
        String authorName,
        Instant publishedAt,
        String date,
        long views) {
    public static AdminArticleResponse from(ArticleResponse article) {
        return new AdminArticleResponse(article.id(), article.title(), article.category(), article.author(),
                article.publishedAt(), article.date(), article.views());
    }
}
