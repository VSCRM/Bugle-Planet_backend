package net.bugleplanet.backend.web;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Article;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.ArticleRepository;
import net.bugleplanet.backend.repository.CategoryRepository;
import net.bugleplanet.backend.repository.SavedArticleRepository;
import net.bugleplanet.backend.repository.UserRepository;
import net.bugleplanet.backend.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class SavedArticleControllerTest {
    private static final Instant PUBLISHED = Instant.parse("2099-06-01T10:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ArticleRepository articles;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private UserRepository users;

    @Autowired
    private SavedArticleRepository saved;

    @Autowired
    private JwtService jwtService;

    private Article saveArticle(String title) {
        Article article = new Article();
        article.setCategory(categories.findByCode("city").orElseThrow());
        article.setPublishedAt(PUBLISHED);
        article.addTranslation("uk", title, "Короткий опис", "Повний текст", "Марія Коваль");
        article.addTranslation("en", title + " (en)", "Short summary", "Full text", "Maria Koval");
        return articles.saveAndFlush(article);
    }

    private User saveUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setNickname(email.substring(0, email.indexOf('@')));
        user.setRole(Role.USER);
        return users.saveAndFlush(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.issue(user);
    }

    private String url(Article article) {
        return "/api/users/me/saved/" + article.getId();
    }

    @Test
    void everyEndpointNeedsASignedInUser() throws Exception {
        Article article = saveArticle("A");

        mockMvc.perform(get("/api/users/me/saved")).andExpect(status().isUnauthorized());
        mockMvc.perform(put(url(article))).andExpect(status().isUnauthorized());
        mockMvc.perform(delete(url(article))).andExpect(status().isUnauthorized());
    }

    @Test
    void theListIsEmptyAtFirst() throws Exception {
        User user = saveUser("reader@example.test");

        mockMvc.perform(get("/api/users/me/saved").header("Authorization", bearer(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void savedArticlesComeNewestSavedFirstWithoutTheFullText() throws Exception {
        User user = saveUser("reader@example.test");
        Article first = saveArticle("First");
        Article second = saveArticle("Second");

        mockMvc.perform(put(url(first)).header("Authorization", bearer(user))).andExpect(status().isNoContent());
        mockMvc.perform(put(url(second)).header("Authorization", bearer(user))).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/users/me/saved").header("Authorization", bearer(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(second.getId().intValue()))
                .andExpect(jsonPath("$[0].title").value("Second"))
                .andExpect(jsonPath("$[0].excerpt").value("Короткий опис"))
                .andExpect(jsonPath("$[0].content").doesNotExist())
                .andExpect(jsonPath("$[1].id").value(first.getId().intValue()));
    }

    @Test
    void theListFollowsAcceptLanguage() throws Exception {
        User user = saveUser("reader@example.test");
        Article article = saveArticle("Title");
        mockMvc.perform(put(url(article)).header("Authorization", bearer(user))).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/users/me/saved")
                        .header("Authorization", bearer(user))
                        .header("Accept-Language", "en"))
                .andExpect(jsonPath("$[0].title").value("Title (en)"))
                .andExpect(jsonPath("$[0].author").value("Maria Koval"));
    }

    @Test
    void savingTwiceIsNotAnErrorAndKeepsOneRow() throws Exception {
        User user = saveUser("reader@example.test");
        Article article = saveArticle("A");

        mockMvc.perform(put(url(article)).header("Authorization", bearer(user))).andExpect(status().isNoContent());
        mockMvc.perform(put(url(article)).header("Authorization", bearer(user))).andExpect(status().isNoContent());

        assertThat(saved.articleIdsOf(user.getId())).containsExactly(article.getId());
    }

    @Test
    void removingTwiceIsNotAnErrorEither() throws Exception {
        User user = saveUser("reader@example.test");
        Article article = saveArticle("A");
        mockMvc.perform(put(url(article)).header("Authorization", bearer(user))).andExpect(status().isNoContent());

        mockMvc.perform(delete(url(article)).header("Authorization", bearer(user))).andExpect(status().isNoContent());
        mockMvc.perform(delete(url(article)).header("Authorization", bearer(user))).andExpect(status().isNoContent());

        assertThat(saved.articleIdsOf(user.getId())).isEmpty();
    }

    @Test
    void removingAnUnknownArticleIsNoContentToo() throws Exception {
        User user = saveUser("reader@example.test");

        mockMvc.perform(delete("/api/users/me/saved/999999999").header("Authorization", bearer(user)))
                .andExpect(status().isNoContent());
    }

    @Test
    void savingAnUnknownArticleIsNotFound() throws Exception {
        User user = saveUser("reader@example.test");

        mockMvc.perform(put("/api/users/me/saved/999999999").header("Authorization", bearer(user)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("article_not_found"));
    }

    @Test
    void everyoneHasTheirOwnList() throws Exception {
        User anna = saveUser("anna@example.test");
        User ivan = saveUser("ivan@example.test");
        Article article = saveArticle("A");
        mockMvc.perform(put(url(article)).header("Authorization", bearer(anna))).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/users/me/saved").header("Authorization", bearer(ivan)))
                .andExpect(jsonPath("$.length()").value(0));

        // Ivan removing the article does not touch Anna's list
        mockMvc.perform(delete(url(article)).header("Authorization", bearer(ivan))).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/users/me/saved").header("Authorization", bearer(anna)))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void aDeletedArticleDisappearsFromTheLists() throws Exception {
        User user = saveUser("reader@example.test");
        Article article = saveArticle("A");
        mockMvc.perform(put(url(article)).header("Authorization", bearer(user))).andExpect(status().isNoContent());

        articles.delete(article);
        articles.flush();

        mockMvc.perform(get("/api/users/me/saved").header("Authorization", bearer(user)))
                .andExpect(jsonPath("$.length()").value(0));
    }
}
