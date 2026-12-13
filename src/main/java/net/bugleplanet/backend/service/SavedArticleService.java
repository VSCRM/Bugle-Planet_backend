package net.bugleplanet.backend.service;

import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.dto.ArticleResponse;
import net.bugleplanet.backend.entity.Article;
import net.bugleplanet.backend.error.ApiException;
import net.bugleplanet.backend.error.ErrorCode;
import net.bugleplanet.backend.repository.ArticleRepository;
import net.bugleplanet.backend.repository.SavedArticleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SavedArticleService {
    private final SavedArticleRepository saved;
    private final ArticleRepository articles;
    private final ImageUrls imageUrls;

    // Newest saved first, in the same shape as the news list (without the full text)
    @Transactional(readOnly = true)
    public List<ArticleResponse> list(Long userId, String locale) {
        List<Long> ids = saved.articleIdsOf(userId);
        if (ids.isEmpty())
            return List.of();
        Map<Long, Article> byId = articles.findAllForReadingByIds(ids).stream()
                .collect(Collectors.toMap(Article::getId, Function.identity(), (a, b) -> a));
        return ids.stream()
                .map(byId::get)
                .filter(article -> article != null && !article.getTranslations().isEmpty())
                .map(article -> ArticleResponse.of(article, locale, false, imageUrls))
                .toList();
    }

    // Idempotent: an article that is already saved stays saved and the answer is the same
    @Transactional
    public void save(Long userId, Long articleId) {
        if (!articles.existsById(articleId))
            throw new ApiException(ErrorCode.ARTICLE_NOT_FOUND, "Article not found");
        saved.saveIfAbsent(userId, articleId);
    }

    // Idempotent as well: removing what is not saved (or does not exist) is not an error
    @Transactional
    public void remove(Long userId, Long articleId) {
        saved.remove(userId, articleId);
    }
}
