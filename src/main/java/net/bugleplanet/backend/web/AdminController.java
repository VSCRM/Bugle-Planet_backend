package net.bugleplanet.backend.web;

import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.dto.AdminArticleResponse;
import net.bugleplanet.backend.dto.AdminUserPatchRequest;
import net.bugleplanet.backend.dto.AdminUserResponse;
import net.bugleplanet.backend.dto.JournalistStatResponse;
import net.bugleplanet.backend.service.AdminService;
import net.bugleplanet.backend.service.ArticleService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.bind.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Only for administrators (SecurityConfig). The administrator always comes from the token.
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService admin;

    @GetMapping("/users")
    public List<AdminUserResponse> users(@RequestParam(value = "query", required = false) String query) {
        return admin.listUsers(query);
    }

    @PatchMapping("/users/{id}")
    public AdminUserResponse updateUser(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                        @RequestBody AdminUserPatchRequest patch) {
        return admin.updateUser(Long.valueOf(jwt.getSubject()), id, patch);
    }

    @GetMapping("/articles")
    public List<AdminArticleResponse> articles(
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return admin.listArticles(ArticleService.localeOf(acceptLanguage));
    }

    @DeleteMapping("/articles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteArticle(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        admin.deleteArticle(Long.valueOf(jwt.getSubject()), id);
    }

    @GetMapping("/stats/journalists")
    public List<JournalistStatResponse> journalistStats(
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return admin.journalistStats(ArticleService.localeOf(acceptLanguage));
    }
}
