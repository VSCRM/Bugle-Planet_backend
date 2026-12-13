package net.bugleplanet.backend.dto;

import net.bugleplanet.backend.entity.Article;
import net.bugleplanet.backend.entity.ArticleTranslation;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.service.ImageUrls;

import java.time.Instant;
import java.time.ZoneId;

// The article as the frontend's ArticleSchema expects it. Null fields are left out of the JSON
// (spring.jackson.default-property-inclusion=non_null), which is what the schema's optional fields need.
public record ArticleResponse(
        Long id,
        String title,
        String category,
        String excerpt,
        String content,
        String author,
        String imageCredit,
        Instant publishedAt,
        long views,
        String date,
        String image,
        boolean featured,
        String sourceName,
        String sourceUrl) {

    private static final ZoneId NEWSROOM_ZONE = ZoneId.of("Europe/Kyiv");

    // withContent=false for lists: the full text is only sent on the article page.
    // The article must have at least one translation.
    public static ArticleResponse of(Article article, String locale, boolean withContent, ImageUrls imageUrls) {
        ArticleTranslation translation = article.translationFor(locale);
        return new ArticleResponse(
                article.getId(),
                translation.getTitle(),
                article.getCategory().nameFor(locale),
                translation.getExcerpt(),
                withContent ? translation.getContent() : null,
                authorName(article, translation),
                article.getImageCredit(),
                article.getPublishedAt(),
                article.getViews(),
                article.getPublishedAt().atZone(NEWSROOM_ZONE).toLocalDate().toString(),
                // An uploaded picture wins over an address elsewhere on the web
                article.getImageId() != null ? imageUrls.of(article.getImageId()) : article.getImageUrl(),
                article.isFeatured(),
                article.getSourceName(),
                article.getSourceUrl());
    }

    // The localized byline of demo news, else the journalist's current name
    private static String authorName(Article article, ArticleTranslation translation) {
        if (translation.getAuthorName() != null && !translation.getAuthorName().isBlank())
            return translation.getAuthorName();
        User author = article.getAuthor();
        if (author == null)
            return null;
        String fullName = author.getFullName();
        return fullName != null && !fullName.isBlank() ? fullName : author.getNickname();
    }
}
