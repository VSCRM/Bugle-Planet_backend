package net.bugleplanet.backend.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.dto.ArticleResponse;
import net.bugleplanet.backend.service.ArticleService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "News",
        description = "Public news: no sign-in needed. Text comes in the language of Accept-Language (uk or en).")
@SecurityRequirements
@RestController
@RequestMapping("/api/articles")
@RequiredArgsConstructor
public class ArticleController {
    private final ArticleService articles;

    @Operation(summary = "All news, newest first", description = "Cards without the full text.")
    @GetMapping
    public List<ArticleResponse> list(
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return articles.list(ArticleService.localeOf(acceptLanguage));
    }

    @Operation(summary = "One news item with the full text")
    @GetMapping("/{id}")
    public ArticleResponse get(
            @PathVariable Long id,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return articles.read(id, ArticleService.localeOf(acceptLanguage));
    }

    // Public, but a valid token is used when it comes along: the author and administrators are not counted.
    // The answer is 204 whether or not the view was counted.
    @Operation(summary = "Count a view",
            description = "Always answers 204, counted or not. A token is optional: the author and administrators are not counted.")
    @PostMapping("/{id}/view")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void countView(@PathVariable Long id, Authentication authentication) {
        Long viewerId = null;
        boolean admin = false;
        if (authentication instanceof JwtAuthenticationToken token) {
            viewerId = Long.valueOf(token.getToken().getSubject());
            admin = token.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        }
        articles.countView(id, viewerId, admin);
    }
}
