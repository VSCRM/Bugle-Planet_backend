package net.bugleplanet.backend.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Admin", description = "Administrators only")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService admin;

    @Operation(summary = "Users", description = "Optional query: a part of the email, nickname or full name, any case.")
    @GetMapping("/users")
    public List<AdminUserResponse> users(@RequestParam(value = "query", required = false) String query) {
        return admin.listUsers(query);
    }

    @Operation(summary = "Change a role or block a user",
            description = "Only the fields that are sent change. Not your own account (cannot_modify_self); the last active administrator stays (last_admin). Takes effect at once.")
    @PatchMapping("/users/{id}")
    public AdminUserResponse updateUser(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                        @RequestBody AdminUserPatchRequest patch) {
        return admin.updateUser(Long.valueOf(jwt.getSubject()), id, patch);
    }

    @Operation(summary = "Every news item for moderation")
    @GetMapping("/articles")
    public List<AdminArticleResponse> articles(
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return admin.listArticles(ArticleService.localeOf(acceptLanguage));
    }

    @Operation(summary = "Delete any news item")
    @DeleteMapping("/articles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteArticle(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        admin.deleteArticle(Long.valueOf(jwt.getSubject()), id);
    }

    @Operation(summary = "Journalists with their numbers",
            description = "Every journalist, also those with no news yet; the most productive first.")
    @GetMapping("/stats/journalists")
    public List<JournalistStatResponse> journalistStats(
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false) String acceptLanguage) {
        return admin.journalistStats(ArticleService.localeOf(acceptLanguage));
    }
}
