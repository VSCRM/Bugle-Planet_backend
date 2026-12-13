package net.bugleplanet.backend.web;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.dto.AdminUserPatchRequest;
import net.bugleplanet.backend.entity.Article;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.error.ApiException;
import net.bugleplanet.backend.error.ErrorCode;
import net.bugleplanet.backend.repository.ArticleRepository;
import net.bugleplanet.backend.repository.CategoryRepository;
import net.bugleplanet.backend.repository.ImageRepository;
import net.bugleplanet.backend.repository.UserRepository;
import net.bugleplanet.backend.security.JwtService;
import net.bugleplanet.backend.service.AdminService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class AdminControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private ArticleRepository articles;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private ImageRepository images;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private AdminService adminService;

    private User saveUser(String email, Role role, String fullName) {
        User user = new User();
        user.setEmail(email);
        user.setNickname(email.substring(0, email.indexOf('@')));
        user.setFullName(fullName);
        user.setRole(role);
        return users.saveAndFlush(user);
    }

    private User admin() {
        return saveUser("admin@example.test", Role.ADMIN, null);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.issue(user);
    }

    private Article saveArticle(User author, String title, Instant publishedAt, long views) {
        Article article = new Article();
        article.setCategory(categories.findByCode("city").orElseThrow());
        article.setAuthor(author);
        article.setPublishedAt(publishedAt);
        article.setViews(views);
        article.addTranslation("uk", title, "Короткий опис", "Повний текст", null);
        return articles.saveAndFlush(article);
    }

    private ResultActions patchUser(User actor, Long targetId, String json) throws Exception {
        return mockMvc.perform(patch("/api/admin/users/" + targetId).header("Authorization", bearer(actor))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void onlyAdministratorsCanUseIt() throws Exception {
        mockMvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        for (Role role : new Role[]{Role.USER, Role.JOURNALIST}) {
            User user = saveUser(role.name().toLowerCase() + "@example.test", role, null);
            mockMvc.perform(get("/api/admin/users").header("Authorization", bearer(user)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("forbidden"));
            mockMvc.perform(get("/api/admin/articles").header("Authorization", bearer(user)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/admin/stats/journalists").header("Authorization", bearer(user)))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void theUserListHasTheTableFieldsAndNoSecrets() throws Exception {
        User admin = admin();
        User olena = saveUser("olena@example.test", Role.JOURNALIST, "Олена Петренко");
        olena.setPasswordHash("secret-hash");
        users.saveAndFlush(olena);

        String body = mockMvc.perform(get("/api/admin/users").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email=='olena@example.test')].fullName").value("Олена Петренко"))
                .andExpect(jsonPath("$[?(@.email=='olena@example.test')].role").value("JOURNALIST"))
                .andExpect(jsonPath("$[?(@.email=='olena@example.test')].enabled").value(true))
                .andExpect(jsonPath("$[?(@.email=='olena@example.test')].createdAt").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("secret-hash").doesNotContain("passwordHash").doesNotContain("googleId");
    }

    @Test
    void theUserListCanBeSearchedByEmailNicknameOrFullNameWithoutCase() throws Exception {
        User admin = admin();
        saveUser("olena@example.test", Role.JOURNALIST, "Олена Петренко");
        saveUser("ivan@example.test", Role.USER, null);

        mockMvc.perform(get("/api/admin/users").param("query", "OLENA").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("olena@example.test"));
        mockMvc.perform(get("/api/admin/users").param("query", "петренко").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/admin/users").param("query", "ivan").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("ivan@example.test"));
        mockMvc.perform(get("/api/admin/users").param("query", "немає такого").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.length()").value(0));
        // The characters of a SQL pattern mean nothing here
        mockMvc.perform(get("/api/admin/users").param("query", "%").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void anAdministratorMakesAUserAJournalist() throws Exception {
        User admin = admin();
        User reader = saveUser("reader@example.test", Role.USER, null);

        patchUser(admin, reader.getId(), "{\"role\":\"JOURNALIST\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("JOURNALIST"))
                .andExpect(jsonPath("$.enabled").value(true));

        // The role works at once, with the token the user already has
        mockMvc.perform(get("/api/journalist/articles").header("Authorization", bearer(reader)))
                .andExpect(status().isOk());
    }

    @Test
    void aBlockedUserIsCutOffAtOnceAndCanBeUnblocked() throws Exception {
        User admin = admin();
        User reader = saveUser("reader@example.test", Role.USER, null);
        String token = bearer(reader);

        patchUser(admin, reader.getId(), "{\"enabled\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.role").value("USER"));
        mockMvc.perform(get("/api/auth/me").header("Authorization", token)).andExpect(status().isUnauthorized());

        patchUser(admin, reader.getId(), "{\"enabled\":true}").andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/me").header("Authorization", token)).andExpect(status().isOk());
    }

    @Test
    void anEmptyPatchChangesNothing() throws Exception {
        User admin = admin();
        User reader = saveUser("reader@example.test", Role.USER, null);

        patchUser(admin, reader.getId(), "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    void anAdministratorCannotChangeTheirOwnAccount() throws Exception {
        User admin = admin();

        patchUser(admin, admin.getId(), "{\"enabled\":false}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("cannot_modify_self"));
        patchUser(admin, admin.getId(), "{\"role\":\"USER\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("cannot_modify_self"));
    }

    @Test
    void anotherAdministratorCanBeDemotedWhileAnActiveOneRemains() throws Exception {
        User first = admin();
        User second = saveUser("second@example.test", Role.ADMIN, null);

        patchUser(first, second.getId(), "{\"role\":\"USER\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void theLastActiveAdministratorStays() {
        User last = admin();
        // The acting administrator was blocked a moment ago (their token no longer works over HTTP, but the
        // service must hold the rule on its own): "last" is the only active administrator left.
        User actor = saveUser("actor@example.test", Role.ADMIN, null);
        actor.setEnabled(false);
        users.saveAndFlush(actor);

        assertThatThrownBy(() -> adminService.updateUser(actor.getId(), last.getId(), new AdminUserPatchRequest(Role.USER, null)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo(ErrorCode.LAST_ADMIN));
        assertThatThrownBy(() -> adminService.updateUser(actor.getId(), last.getId(), new AdminUserPatchRequest(null, false)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo(ErrorCode.LAST_ADMIN));

        assertThat(users.countByRoleAndEnabledTrue(Role.ADMIN)).isEqualTo(1);
    }

    @Test
    void anUnknownUserAndABadRoleAreRefused() throws Exception {
        User admin = admin();

        patchUser(admin, 999999999L, "{\"role\":\"USER\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("user_not_found"));
        User reader = saveUser("reader@example.test", Role.USER, null);
        patchUser(admin, reader.getId(), "{\"role\":\"SUPERUSER\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"));
    }

    @Test
    void theModerationListHoldsEveryNewsItemNewestFirst() throws Exception {
        User admin = admin();
        User olena = saveUser("olena@example.test", Role.JOURNALIST, "Олена Петренко");
        Article older = saveArticle(olena, "Старіша новина", Instant.parse("2099-06-01T10:00:00Z"), 3);
        Article demo = saveArticle(null, "Демо новина без автора", Instant.parse("2099-06-02T10:00:00Z"), 0);

        mockMvc.perform(get("/api/admin/articles").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(demo.getId().intValue()))
                .andExpect(jsonPath("$[0].authorName").doesNotExist())
                .andExpect(jsonPath("$[1].id").value(older.getId().intValue()))
                .andExpect(jsonPath("$[1].title").value("Старіша новина"))
                .andExpect(jsonPath("$[1].category").value("Місто"))
                .andExpect(jsonPath("$[1].authorName").value("Олена Петренко"))
                .andExpect(jsonPath("$[1].date").value("2099-06-01"))
                .andExpect(jsonPath("$[1].publishedAt").isString())
                .andExpect(jsonPath("$[1].views").value(3));
    }

    @Test
    void anAdministratorDeletesAnyNewsItem() throws Exception {
        User admin = admin();
        User olena = saveUser("olena@example.test", Role.JOURNALIST, null);
        Article article = saveArticle(olena, "Новина для видалення", Instant.parse("2099-06-01T10:00:00Z"), 0);

        mockMvc.perform(delete("/api/admin/articles/" + article.getId()).header("Authorization", bearer(admin)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/articles/" + article.getId())).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/admin/articles/" + article.getId()).header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("article_not_found"));
    }

    @Test
    void deletingNewsAlsoDeletesItsPicture() throws Exception {
        User admin = admin();
        User olena = saveUser("olena@example.test", Role.JOURNALIST, null);
        String body = mockMvc.perform(multipart("/api/images")
                        .file(new MockMultipartFile("file", "a.png", "image/png", ImageControllerTest.PNG))
                        .param("kind", "article")
                        .header("Authorization", bearer(olena)))
                .andReturn().getResponse().getContentAsString();
        Long imageId = Long.valueOf(body.replaceAll(".*\"id\":\"(\\d+)\".*", "$1"));
        Article article = saveArticle(olena, "Новина з картинкою", Instant.parse("2099-06-01T10:00:00Z"), 0);
        article.setImageId(imageId);
        articles.saveAndFlush(article);

        mockMvc.perform(delete("/api/admin/articles/" + article.getId()).header("Authorization", bearer(admin)))
                .andExpect(status().isNoContent());

        assertThat(images.existsById(imageId)).isFalse();
    }

    @Test
    void theStatisticsListEveryJournalistMostProductiveFirst() throws Exception {
        User admin = admin();
        User olena = saveUser("olena@example.test", Role.JOURNALIST, "Олена Петренко");
        User ivan = saveUser("ivan@example.test", Role.JOURNALIST, "Іван Мельник");
        User newcomer = saveUser("anna@example.test", Role.JOURNALIST, "Анна Нова");
        saveUser("reader@example.test", Role.USER, null);
        saveArticle(ivan, "Новина Івана", Instant.parse("2099-06-01T10:00:00Z"), 4);
        saveArticle(olena, "Перша новина Олени", Instant.parse("2099-06-01T10:00:00Z"), 10);
        Article latest = saveArticle(olena, "Друга новина Олени", Instant.parse("2099-06-03T10:00:00Z"), 5);

        mockMvc.perform(get("/api/admin/stats/journalists").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(olena.getId().intValue()))
                .andExpect(jsonPath("$[0].fullName").value("Олена Петренко"))
                .andExpect(jsonPath("$[0].email").value("olena@example.test"))
                .andExpect(jsonPath("$[0].newsCount").value(2))
                .andExpect(jsonPath("$[0].totalViews").value(15))
                .andExpect(jsonPath("$[0].lastPublishedAt").value("2099-06-03T10:00:00Z"))
                .andExpect(jsonPath("$[0].articles.length()").value(2))
                .andExpect(jsonPath("$[0].articles[0].id").value(latest.getId().intValue()))
                .andExpect(jsonPath("$[0].articles[0].title").value("Друга новина Олени"))
                .andExpect(jsonPath("$[0].articles[0].views").value(5))
                .andExpect(jsonPath("$[1].id").value(ivan.getId().intValue()))
                .andExpect(jsonPath("$[1].newsCount").value(1))
                .andExpect(jsonPath("$[2].id").value(newcomer.getId().intValue()))
                .andExpect(jsonPath("$[2].newsCount").value(0))
                .andExpect(jsonPath("$[2].totalViews").value(0))
                .andExpect(jsonPath("$[2].lastPublishedAt").doesNotExist())
                .andExpect(jsonPath("$[2].articles.length()").value(0));
    }

    @Test
    void aJournalistWithoutAFullNameShowsTheNickname() throws Exception {
        User admin = admin();
        saveUser("olena@example.test", Role.JOURNALIST, null);

        mockMvc.perform(get("/api/admin/stats/journalists").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$[0].fullName").value("olena"));
    }
}
