package net.bugleplanet.backend.web;

import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.dto.ArticleResponse;
import net.bugleplanet.backend.service.ArticleService;
import net.bugleplanet.backend.service.SavedArticleService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.bind.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// The user always comes from the token, so nobody can read or change another user's list
@RestController
@RequestMapping("/api/users/me/saved")
@RequiredArgsConstructor
public class SavedArticleController {
    private final SavedArticleService savedArticles;

    @GetMapping
    public List<ArticleResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return savedArticles.list(Long.valueOf(jwt.getSubject()), ArticleService.localeOf(acceptLanguage));
    }

    @PutMapping("/{articleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@AuthenticationPrincipal Jwt jwt, @PathVariable Long articleId) {
        savedArticles.save(Long.valueOf(jwt.getSubject()), articleId);
    }

    @DeleteMapping("/{articleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal Jwt jwt, @PathVariable Long articleId) {
        savedArticles.remove(Long.valueOf(jwt.getSubject()), articleId);
    }
}
