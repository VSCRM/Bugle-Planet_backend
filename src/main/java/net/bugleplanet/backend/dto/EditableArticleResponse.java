package net.bugleplanet.backend.dto;

import net.bugleplanet.backend.entity.Article;
import net.bugleplanet.backend.entity.ArticleTranslation;
import net.bugleplanet.backend.service.ImageUrls;

// A journalist's own article as the editor loads it. The category is the Ukrainian name: it is the value of the editor's category list.
public record EditableArticleResponse(
        Long id,
        String title,
        String category,
        String excerpt,
        String content,
        String image,
        String imageId,
        String imageCredit) {

    public static EditableArticleResponse of(Article article, String locale, ImageUrls imageUrls) {
        ArticleTranslation translation = article.translationFor(locale);
        Long imageId = article.getImageId();
        return new EditableArticleResponse(
                article.getId(),
                translation.getTitle(),
                article.getCategory().getNameUk(),
                translation.getExcerpt(),
                translation.getContent(),
                imageId != null ? imageUrls.of(imageId) : article.getImageUrl(),
                imageId == null ? null : String.valueOf(imageId),
                article.getImageCredit());
    }
}
