package net.bugleplanet.backend.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.dto.ArticleResponse;
import net.bugleplanet.backend.service.ArticleService;
import net.bugleplanet.backend.service.SavedArticleService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.bind.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// The user always comes from the token, so nobody can read or change another user's list
@Tag(name = "Saved news", description = "The signed-in user's reading list")
@RestController
@RequestMapping("/api/users/me/saved")
@RequiredArgsConstructor
public class SavedArticleController {
    private final SavedArticleService savedArticles;

    @Operation(summary = "My saved news", description = "In the order they were saved, newest first.")
    @GetMapping
    public List<ArticleResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return savedArticles.list(Long.valueOf(jwt.getSubject()), ArticleService.localeOf(acceptLanguage));
    }

    @Operation(summary = "Save a news item",
            description = "Idempotent: saving it twice is fine. 404 article_not_found for an unknown item.")
    @PutMapping("/{articleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@AuthenticationPrincipal Jwt jwt, @PathVariable Long articleId) {
        savedArticles.save(Long.valueOf(jwt.getSubject()), articleId);
    }

    @Operation(summary = "Remove a news item from my list", description = "Idempotent.")
    @DeleteMapping("/{articleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable Long articleId) {
        savedArticles.remove(Long.valueOf(jwt.getSubject()), articleId);
    }
}
