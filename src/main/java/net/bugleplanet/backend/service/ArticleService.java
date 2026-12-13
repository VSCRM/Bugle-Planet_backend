package net.bugleplanet.backend.service;

import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.dto.ArticleResponse;
import net.bugleplanet.backend.entity.Article;
import net.bugleplanet.backend.error.ApiException;
import net.bugleplanet.backend.error.ErrorCode;
import net.bugleplanet.backend.repository.ArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ArticleService {
    private final ArticleRepository articles;
    private final ImageUrls imageUrls;

    // The site has two languages. "en", "en-US,en;q=0.9" and so on mean English; anything else is Ukrainian.
    public static String localeOf(String acceptLanguage) {
        if (acceptLanguage == null || acceptLanguage.isBlank())
            return "uk";
        String first = acceptLanguage.split(",")[0].trim().toLowerCase();
        return first.startsWith("en") ? "en" : "uk";
    }

    @Transactional(readOnly = true)
    public List<ArticleResponse> list(String locale) {
        return articles.findAllForReading().stream()
                // An article without any text cannot be shown (the database does not forbid it, so be safe)
                .filter(article -> !article.getTranslations().isEmpty())
                .map(article -> ArticleResponse.of(article, locale, false, imageUrls))
                .toList();
    }

    // Reading never changes the counter: a view is reported separately by countView
    @Transactional(readOnly = true)
    public ArticleResponse read(Long id, String locale) {
        Article article = articles.findForReading(id).orElseThrow(ArticleService::notFound);
        if (article.getTranslations().isEmpty())
            throw notFound();
        return ArticleResponse.of(article, locale, true, imageUrls);
    }

    // viewerId is null for an anonymous reader. The author's own openings and an administrator's checks are not
    // views. The caller answers the same either way, so the response does not tell who is who.
    @Transactional
    public void countView(Long id, Long viewerId, boolean admin) {
        if (!articles.existsById(id))
            throw notFound();
        if (admin)
            return;
        if (viewerId != null && articles.existsByIdAndAuthorId(id, viewerId))
            return;
        articles.incrementViews(id);
    }

    private static ApiException notFound() {
        return new ApiException(ErrorCode.ARTICLE_NOT_FOUND, "Article not found");
    }
}
