package net.bugleplanet.backend.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.dto.EditableArticleResponse;
import net.bugleplanet.backend.dto.JournalistArticleRequest;
import net.bugleplanet.backend.dto.MyArticleResponse;
import net.bugleplanet.backend.service.ArticleService;
import net.bugleplanet.backend.service.JournalistArticleService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.bind.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Only for journalists (SecurityConfig). The journalist always comes from the token, never from the URL or the body.
@RestController
@RequestMapping("/api/journalist/articles")
@RequiredArgsConstructor
public class JournalistArticleController {
    private final JournalistArticleService service;

    @GetMapping
    public List<MyArticleResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return service.list(userId(jwt), ArticleService.localeOf(acceptLanguage));
    }

    @GetMapping("/{id}")
    public EditableArticleResponse get(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return service.get(userId(jwt), id, ArticleService.localeOf(acceptLanguage));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EditableArticleResponse create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody JournalistArticleRequest request,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return service.create(userId(jwt), ArticleService.localeOf(acceptLanguage), request);
    }

    @PutMapping("/{id}")
    public EditableArticleResponse update(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody JournalistArticleRequest request,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return service.update(userId(jwt), id, ArticleService.localeOf(acceptLanguage), request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        service.delete(userId(jwt), id);
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
