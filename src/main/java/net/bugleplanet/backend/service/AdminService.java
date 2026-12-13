package net.bugleplanet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.bugleplanet.backend.dto.*;
import net.bugleplanet.backend.entity.Article;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.error.ApiException;
import net.bugleplanet.backend.error.ErrorCode;
import net.bugleplanet.backend.repository.ArticleRepository;
import net.bugleplanet.backend.repository.ImageRepository;
import net.bugleplanet.backend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

// Everything the administrator does. The controller is open to ADMIN only (SecurityConfig).
@Log4j2
@Service
@RequiredArgsConstructor
public class AdminService {
    private final UserRepository users;
    private final ArticleRepository articles;
    private final ImageRepository images;
    private final ImageUrls imageUrls;

    @Transactional(readOnly = true)
    public List<AdminUserResponse> listUsers(String query) {
        String needle = query == null ? "": query.trim().toLowerCase(Locale.ROOT);
        List<User> found = needle.isEmpty() ? users.findAllByOrderByIdAsc(): users.search(needle);
        return found.stream().map(AdminUserResponse::from).toList();
    }

    // Changes the role and/or blocks or unblocks an account. Two rules protect the site:
    //  - nobody changes their own account here (an administrator cannot lock themselves out by mistake)
    //  - the last active administrator stays an active administrator
    // A blocked or demoted user is cut off at once: the token is checked against the database on every request.
    @Transactional
    public AdminUserResponse updateUser(Long adminId, Long targetId, AdminUserPatchRequest patch) {
        if (adminId.equals(targetId))
            throw new ApiException(ErrorCode.CANNOT_MODIFY_SELF, "You cannot change your own account here");

        // Administrators who change accounts at the same moment queue up here, so the check below is reliable
        users.lockAllByRole(Role.ADMIN);
        User target = users.findByIdForUpdate(targetId)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND, "User not found"));

        Role newRole = patch.role() != null ? patch.role(): target.getRole();
        boolean newEnabled = patch.enabled() != null ? patch.enabled(): target.isEnabled();

        boolean stopsBeingActiveAdmin = target.getRole() == Role.ADMIN && target.isEnabled()
                && (!newEnabled || newRole != Role.ADMIN);
        if (stopsBeingActiveAdmin && users.countByRoleAndEnabledTrue(Role.ADMIN) <= 1)
            throw new ApiException(ErrorCode.LAST_ADMIN, "The last administrator cannot be removed");

        target.setRole(newRole);
        target.setEnabled(newEnabled);
        log.info("Administrator id={} set user id={} to role={} enabled={}", adminId, targetId, newRole, newEnabled);
        return AdminUserResponse.from(target);
    }

    // Every published news item, newest first, for moderation
    @Transactional(readOnly = true)
    public List<AdminArticleResponse> listArticles(String locale) {
        return articles.findAllForReading().stream()
                .filter(article -> !article.getTranslations().isEmpty())
                .map(article -> AdminArticleResponse.from(ArticleResponse.of(article, locale, false, imageUrls)))
                .toList();
    }

    // Moderation: the administrator removes any news item (demo news included). Readers' saved lists lose it
    // through the database; its picture goes with it when nothing else uses the picture.
    @Transactional
    public void deleteArticle(Long adminId, Long articleId) {
        Article article = articles.findById(articleId)
                .orElseThrow(() -> new ApiException(ErrorCode.ARTICLE_NOT_FOUND, "Article not found"));
        Long imageId = article.getImageId();
        articles.delete(article);
        articles.flush();
        if (imageId != null && !articles.existsByImageId(imageId))
            images.deleteById(imageId);
        log.info("Administrator id={} deleted article id={}", adminId, articleId);
    }

    // Every journalist (also the ones who have not written yet): the number of news items, the views, the headlines.
    // Most productive first, then by name.
    @Transactional(readOnly = true)
    public List<JournalistStatResponse> journalistStats(String locale) {
        Map<Long, List<MyArticleResponse>> byAuthor = new HashMap<>();
        for (Article article : articles.findAllWithAuthor()) {
            if (article.getTranslations().isEmpty())
                continue;
            byAuthor.computeIfAbsent(article.getAuthor().getId(), id -> new java.util.ArrayList<>())
                    .add(MyArticleResponse.of(article, locale));
        }

        return users.findAllByRoleOrderByIdAsc(Role.JOURNALIST).stream()
                .map(journalist -> {
                    List<MyArticleResponse> own = byAuthor.getOrDefault(journalist.getId(), List.of());
                    Instant last = own.isEmpty() ? null: own.get(0).publishedAt();
                    return new JournalistStatResponse(journalist.getId(), displayName(journalist), journalist.getEmail(),
                            own.size(), own.stream().mapToLong(MyArticleResponse::views).sum(), last, own);
                })
                .sorted(Comparator.comparingInt(JournalistStatResponse::newsCount).reversed()
                        .thenComparing(JournalistStatResponse::fullName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static String displayName(User user) {
        String fullName = user.getFullName();
        return fullName != null && !fullName.isBlank() ? fullName: user.getNickname();
    }
}
