package net.bugleplanet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.bugleplanet.backend.dto.EditableArticleResponse;
import net.bugleplanet.backend.dto.JournalistArticleRequest;
import net.bugleplanet.backend.dto.MyArticleResponse;
import net.bugleplanet.backend.entity.Article;
import net.bugleplanet.backend.entity.ArticleTranslation;
import net.bugleplanet.backend.entity.Category;
import net.bugleplanet.backend.entity.Image;
import net.bugleplanet.backend.error.ApiException;
import net.bugleplanet.backend.error.ErrorCode;
import net.bugleplanet.backend.repository.ArticleRepository;
import net.bugleplanet.backend.repository.CategoryRepository;
import net.bugleplanet.backend.repository.ImageRepository;
import net.bugleplanet.backend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

// Everything here works on the journalist's OWN articles only: the user id always comes from the token, and somebody else's article is answered exactly like a missing one, so its existence is not revealed.
@Log4j2
@Service
@RequiredArgsConstructor
public class JournalistArticleService {
    private final ArticleRepository articles;
    private final CategoryRepository categories;
    private final ImageRepository images;
    private final ImageService imageService;
    private final UserRepository users;
    private final ImageUrls imageUrls;

    @Transactional(readOnly = true)
    public List<MyArticleResponse> list(Long userId, String locale) {
        return articles.findAllByAuthorForReading(userId).stream()
                .filter(article -> !article.getTranslations().isEmpty())
                .map(article -> MyArticleResponse.of(article, locale))
                .toList();
    }

    @Transactional(readOnly = true)
    public EditableArticleResponse get(Long userId, Long id, String locale) {
        return EditableArticleResponse.of(own(userId, id), locale, imageUrls);
    }

    // The text is stored in the language the journalist works in (the language of the site at that moment);
    // readers of the other language see it too, because the article falls back to the language that exists
    @Transactional
    public EditableArticleResponse create(Long userId, String locale, JournalistArticleRequest request) {
        String title = request.title().trim();
        String excerpt = request.excerpt().trim();
        String content = request.content().trim();
        checkLengths(title, excerpt, content);
        Category category = categoryOf(request.category());
        Long imageId = checkedImage(userId, request, 0L);

        Article article = new Article();
        article.setCategory(category);
        article.setAuthor(users.getReferenceById(userId));
        article.setImageId(imageId);
        article.setImageCredit(blankToNull(request.imageCredit()));
        article.setPublishedAt(Instant.now());
        // No author name in the translation: the byline is the journalist's current name
        article.addTranslation(locale, title, excerpt, content, null);
        articles.saveAndFlush(article);

        log.info("Journalist id={} published article id={}", userId, article.getId());
        return EditableArticleResponse.of(article, locale, imageUrls);
    }

    // Changes the text the editor showed (the language the article has), keeps the date, the views and the author
    @Transactional
    public EditableArticleResponse update(Long userId, Long id, String locale, JournalistArticleRequest request) {
        Article article = own(userId, id);
        String title = request.title().trim();
        String excerpt = request.excerpt().trim();
        String content = request.content().trim();
        checkLengths(title, excerpt, content);
        Category category = categoryOf(request.category());
        Long newImage = checkedImage(userId, request, id);
        Long oldImage = article.getImageId();

        ArticleTranslation translation = article.translationFor(locale);
        translation.setTitle(title);
        translation.setExcerpt(excerpt);
        translation.setContent(content);
        article.setCategory(category);
        article.setImageId(newImage);
        article.setImageCredit(blankToNull(request.imageCredit()));
        article.setUpdatedAt(Instant.now());
        articles.saveAndFlush(article);

        // The replaced or removed picture is not used by anything now: do not keep it
        deleteImageIfUnused(oldImage);

        log.info("Journalist id={} changed article id={}", userId, id);
        return EditableArticleResponse.of(article, locale, imageUrls);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        Article article = own(userId, id);
        Long imageId = article.getImageId();
        articles.delete(article);
        articles.flush();
        deleteImageIfUnused(imageId);
        log.info("Journalist id={} deleted article id={}", userId, id);
    }

    private Article own(Long userId, Long id) {
        Article article = articles.findOwnForReading(id, userId)
                .orElseThrow(() -> new ApiException(ErrorCode.ARTICLE_NOT_FOUND, "Article not found"));
        if (article.getTranslations().isEmpty())
            throw new ApiException(ErrorCode.ARTICLE_NOT_FOUND, "Article not found");
        return article;
    }

    // The annotations check the raw text; spaces around it do not count
    private static void checkLengths(String title, String excerpt, String content) {
        if (title.length() < 5 || excerpt.length() < 20 || content.length() < 100)
            throw new ApiException(ErrorCode.INVALID_INPUT, "The headline, summary or text is too short");
    }

    private Category categoryOf(String name) {
        return categories.findByNameUk(name.trim())
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_INPUT, "Unknown category"));
    }

    // null = no picture. With a picture: the rights must be confirmed, and the picture must be an article picture this journalist uploaded and no other article uses.
    // currentId is the article being changed (0 for a new one).
    private Long checkedImage(Long userId, JournalistArticleRequest request, Long currentId) {
        if (request.imageId() == null || request.imageId().isBlank())
            return null;
        if (!Boolean.TRUE.equals(request.rightsConfirmed()))
            throw new ApiException(ErrorCode.RIGHTS_REQUIRED, "Confirm the rights to the picture");
        Long id;
        try {
            id = Long.valueOf(request.imageId().trim());
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "imageId is not a picture id");
        }
        if (!images.existsByIdAndKindAndOwnerId(id, Image.KIND_ARTICLE, userId)
                || articles.existsByImageIdAndIdNot(id, currentId))
            throw new ApiException(ErrorCode.INVALID_INPUT, "Unknown picture");
        return id;
    }

    private void deleteImageIfUnused(Long imageId) {
        if (imageId != null && !articles.existsByImageId(imageId))
            imageService.delete(imageId);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null: value.trim();
    }
}
