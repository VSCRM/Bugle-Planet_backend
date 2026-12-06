package net.bugleplanet.backend.web;

import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.dto.ArticleResponse;
import net.bugleplanet.backend.service.ArticleService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/articles")
@RequiredArgsConstructor
public class ArticleController {
    private final ArticleService articles;

    @GetMapping
    public List<ArticleResponse> list(
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return articles.list(ArticleService.localeOf(acceptLanguage));
    }

    @GetMapping("/{id}")
    public ArticleResponse get(
            @PathVariable Long id,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return articles.read(id, ArticleService.localeOf(acceptLanguage));
    }

    // Public, but a valid token is used when it comes along: the author and administrators are not counted.
    // The answer is 204 whether or not the view was counted.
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
