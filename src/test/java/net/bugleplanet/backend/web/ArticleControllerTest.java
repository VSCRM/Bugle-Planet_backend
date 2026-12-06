package net.bugleplanet.backend.web;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Article;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.ArticleRepository;
import net.bugleplanet.backend.repository.CategoryRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class ArticleControllerTest {
    // Far in the future, so these always sort before any demo news added later
    private static final Instant NEWEST = Instant.parse("2099-06-02T10:00:00Z");
    private static final Instant OLDER = Instant.parse("2099-06-01T10:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ArticleRepository articles;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private UserRepository users;

    @Autowired
    private JwtService jwtService;

    private Article saveArticle(String categoryCode, Instant publishedAt) {
        Article article = new Article();
        article.setCategory(categories.findByCode(categoryCode).orElseThrow());
        article.setPublishedAt(publishedAt);
        article.addTranslation("uk", "Заголовок", "Короткий опис", "Повний текст", "Марія Коваль");
        article.addTranslation("en", "Title", "Short summary", "Full text", "Maria Koval");
        return articles.saveAndFlush(article);
    }

    private User saveUser(String email, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setNickname(email.substring(0, email.indexOf('@')));
        user.setRole(role);
        return users.saveAndFlush(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.issue(user);
    }

    @Test
    void theListIsPublicNewestFirstAndHasNoContent() throws Exception {
        Article older = saveArticle("sports", OLDER);
        Article newer = saveArticle("city", NEWEST);

        mockMvc.perform(get("/api/articles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(newer.getId().intValue()))
                .andExpect(jsonPath("$[1].id").value(older.getId().intValue()))
                .andExpect(jsonPath("$[0].title").value("Заголовок"))
                .andExpect(jsonPath("$[0].category").value("Місто"))
                .andExpect(jsonPath("$[0].excerpt").value("Короткий опис"))
                .andExpect(jsonPath("$[0].author").value("Марія Коваль"))
                .andExpect(jsonPath("$[0].date").value("2099-06-02"))
                .andExpect(jsonPath("$[0].views").value(0))
                .andExpect(jsonPath("$[0].featured").value(false))
                .andExpect(jsonPath("$[0].content").doesNotExist());
    }

    @Test
    void acceptLanguageChoosesTheLanguage() throws Exception {
        saveArticle("sports", NEWEST);

        mockMvc.perform(get("/api/articles").header("Accept-Language", "en"))
                .andExpect(jsonPath("$[0].title").value("Title"))
                .andExpect(jsonPath("$[0].category").value("Sports"))
                .andExpect(jsonPath("$[0].author").value("Maria Koval"));
        mockMvc.perform(get("/api/articles").header("Accept-Language", "en-US,en;q=0.9"))
                .andExpect(jsonPath("$[0].title").value("Title"));
        mockMvc.perform(get("/api/articles").header("Accept-Language", "de"))
                .andExpect(jsonPath("$[0].title").value("Заголовок"));
    }

    @Test
    void aMissingTranslationFallsBackToTheOtherLanguage() throws Exception {
        Article article = new Article();
        article.setCategory(categories.findByCode("science").orElseThrow());
        article.setPublishedAt(NEWEST);
        article.addTranslation("uk", "Лише українською", "Опис", null, null);
        articles.saveAndFlush(article);

        mockMvc.perform(get("/api/articles").header("Accept-Language", "en"))
                .andExpect(jsonPath("$[0].title").value("Лише українською"))
                .andExpect(jsonPath("$[0].category").value("Science"));
    }

    @Test
    void theArticlePageHasTheFullTextAndNeverCountsAView() throws Exception {
        Article article = saveArticle("culture", NEWEST);
        String url = "/api/articles/" + article.getId();

        mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(article.getId().intValue()))
                .andExpect(jsonPath("$.content").value("Повний текст"))
                .andExpect(jsonPath("$.views").value(0));
        mockMvc.perform(get(url).header("Accept-Language", "en"))
                .andExpect(jsonPath("$.content").value("Full text"))
                .andExpect(jsonPath("$.views").value(0));
    }

    @Test
    void anUnknownArticleIsNotFound() throws Exception {
        mockMvc.perform(get("/api/articles/999999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("article_not_found"));
    }

    @Test
    void aNonNumericIdIsABadRequest() throws Exception {
        mockMvc.perform(get("/api/articles/abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theDateIsTheKyivDateOfThePublicationMoment() throws Exception {
        // 22:30 UTC on 1 January is already 2 January 00:30 in Kyiv (UTC+2 in winter)
        Article article = saveArticle("city", Instant.parse("2099-01-01T22:30:00Z"));

        mockMvc.perform(get("/api/articles/" + article.getId()))
                .andExpect(jsonPath("$.date").value("2099-01-02"))
                .andExpect(jsonPath("$.publishedAt").value("2099-01-01T22:30:00Z"));
    }

    @Test
    void theAuthorComesFromTheAccountWhenTheTranslationHasNoByline() throws Exception {
        User journalist = saveUser("olena@example.test", Role.JOURNALIST);
        Article article = new Article();
        article.setCategory(categories.findByCode("culture").orElseThrow());
        article.setAuthor(journalist);
        article.setPublishedAt(NEWEST);
        article.addTranslation("uk", "Моя стаття", "Опис", "Текст", null);
        articles.saveAndFlush(article);

        mockMvc.perform(get("/api/articles/" + article.getId()))
                .andExpect(jsonPath("$.author").value("olena"));

        journalist.setFullName("Олена Вишнева");
        users.saveAndFlush(journalist);
        mockMvc.perform(get("/api/articles/" + article.getId()))
                .andExpect(jsonPath("$.author").value("Олена Вишнева"));
    }

    @Test
    void emptyFieldsAreOmittedAndTheSourceAndPictureAreSentWhenSet() throws Exception {
        Article plain = saveArticle("city", OLDER);
        mockMvc.perform(get("/api/articles/" + plain.getId()))
                .andExpect(jsonPath("$.image").doesNotExist())
                .andExpect(jsonPath("$.imageCredit").doesNotExist())
                .andExpect(jsonPath("$.sourceName").doesNotExist())
                .andExpect(jsonPath("$.sourceUrl").doesNotExist());

        Article imported = saveArticle("world", NEWEST);
        imported.setImageUrl("https://images.example.test/1.jpg");
        imported.setImageCredit("Photo: Example");
        imported.setSourceName("Example News");
        imported.setSourceUrl("https://example.test/news/1");
        imported.setFeatured(true);
        articles.saveAndFlush(imported);
        mockMvc.perform(get("/api/articles/" + imported.getId()))
                .andExpect(jsonPath("$.image").value("https://images.example.test/1.jpg"))
                .andExpect(jsonPath("$.imageCredit").value("Photo: Example"))
                .andExpect(jsonPath("$.sourceName").value("Example News"))
                .andExpect(jsonPath("$.sourceUrl").value("https://example.test/news/1"))
                .andExpect(jsonPath("$.featured").value(true));
    }

    // ---- views ----

    @Test
    void anAnonymousReaderAndASignedInReaderAreCounted() throws Exception {
        Article article = saveArticle("culture", NEWEST);
        User reader = saveUser("reader@example.test", Role.USER);
        String view = "/api/articles/" + article.getId() + "/view";

        mockMvc.perform(post(view)).andExpect(status().isNoContent());
        mockMvc.perform(post(view).header("Authorization", bearer(reader))).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/articles/" + article.getId()))
                .andExpect(jsonPath("$.views").value(2));
        // The list shows the same number
        mockMvc.perform(get("/api/articles"))
                .andExpect(jsonPath("$[0].views").value(2));
    }

    @Test
    void theAuthorsOwnOpeningIsNotCounted() throws Exception {
        User journalist = saveUser("author@example.test", Role.JOURNALIST);
        Article article = saveArticle("culture", NEWEST);
        article.setAuthor(journalist);
        articles.saveAndFlush(article);

        mockMvc.perform(post("/api/articles/" + article.getId() + "/view")
                        .header("Authorization", bearer(journalist)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/articles/" + article.getId()))
                .andExpect(jsonPath("$.views").value(0));
    }

    @Test
    void anotherJournalistIsAReaderLikeAnyoneElse() throws Exception {
        User author = saveUser("author@example.test", Role.JOURNALIST);
        User other = saveUser("other@example.test", Role.JOURNALIST);
        Article article = saveArticle("culture", NEWEST);
        article.setAuthor(author);
        articles.saveAndFlush(article);

        mockMvc.perform(post("/api/articles/" + article.getId() + "/view")
                        .header("Authorization", bearer(other)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/articles/" + article.getId()))
                .andExpect(jsonPath("$.views").value(1));
    }

    @Test
    void anAdministratorsOpeningIsNotCounted() throws Exception {
        User admin = saveUser("admin@example.test", Role.ADMIN);
        Article article = saveArticle("culture", NEWEST);

        mockMvc.perform(post("/api/articles/" + article.getId() + "/view")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/articles/" + article.getId()))
                .andExpect(jsonPath("$.views").value(0));
    }

    @Test
    void countingAViewOfAnUnknownArticleIsNotFound() throws Exception {
        mockMvc.perform(post("/api/articles/999999999/view"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("article_not_found"));
    }

    @Test
    void aBadTokenOnTheViewRequestIsRejected() throws Exception {
        Article article = saveArticle("culture", NEWEST);

        mockMvc.perform(post("/api/articles/" + article.getId() + "/view")
                        .header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }
}
