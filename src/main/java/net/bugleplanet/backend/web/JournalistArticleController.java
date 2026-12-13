package net.bugleplanet.backend.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Only for journalists (SecurityConfig). The journalist always comes from the token, never from the URL or the body.
@Tag(name = "Journalist", description = "A journalist's own news. Somebody else's news is always 404.")
@RestController
@RequestMapping("/api/journalist/articles")
@RequiredArgsConstructor
public class JournalistArticleController {
    private final JournalistArticleService service;

    @Operation(summary = "My news", description = "Newest first.")
    @GetMapping
    public List<MyArticleResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return service.list(userId(jwt), ArticleService.localeOf(acceptLanguage));
    }

    @Operation(summary = "One of my news items for editing",
            description = "Category in Ukrainian, text in the language of Accept-Language.")
    @GetMapping("/{id}")
    public EditableArticleResponse get(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return service.get(userId(jwt), id, ArticleService.localeOf(acceptLanguage));
    }

    @Operation(summary = "Publish a news item",
            description = "rightsConfirmed must be true when a picture is attached. The text is saved in the language of Accept-Language.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EditableArticleResponse create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody JournalistArticleRequest request,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return service.create(userId(jwt), ArticleService.localeOf(acceptLanguage), request);
    }

    @Operation(summary = "Change my news item", description = "A picture that is no longer used is deleted.")
    @PutMapping("/{id}")
    public EditableArticleResponse update(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
            @Valid @RequestBody JournalistArticleRequest request,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return service.update(userId(jwt), id, ArticleService.localeOf(acceptLanguage), request);
    }

    @Operation(summary = "Delete my news item")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        service.delete(userId(jwt), id);
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
