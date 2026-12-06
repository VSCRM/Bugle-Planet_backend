package net.bugleplanet.backend.web;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Article;
import net.bugleplanet.backend.repository.ArticleRepository;
import net.bugleplanet.backend.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Checks the demo news that the V6 migration puts into every fresh database
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class SeedArticlesTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ArticleRepository articles;

    @Autowired
    private CategoryRepository categories;

    @Test
    void sixteenArticlesExistInBothLanguages() {
        Integer articleCount = jdbc.queryForObject("SELECT count(*) FROM articles WHERE id <= 16", Integer.class);
        Integer uk = jdbc.queryForObject(
                "SELECT count(*) FROM article_translations WHERE article_id <= 16 AND locale = 'uk'", Integer.class);
        Integer en = jdbc.queryForObject(
                "SELECT count(*) FROM article_translations WHERE article_id <= 16 AND locale = 'en'", Integer.class);

        assertThat(articleCount).isEqualTo(16);
        assertThat(uk).isEqualTo(16);
        assertThat(en).isEqualTo(16);
    }

    @Test
    void everyDemoArticleHasARealTextNotAStub() {
        Integer shortOnes = jdbc.queryForObject(
                "SELECT count(*) FROM article_translations WHERE article_id <= 16 AND length(content) < 1000",
                Integer.class);

        assertThat(shortOnes).isZero();
    }

    @Test
    void theFirstArticleIsTheFeaturedOneInBothLanguages() throws Exception {
        mockMvc.perform(get("/api/articles/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title")
                        .value("У Калуші до Дня волонтерів відзначили 123 людей і 26 колективів"))
                .andExpect(jsonPath("$.category").value("Суспільство"))
                .andExpect(jsonPath("$.author").value("Редакція Bugle Planet"))
                .andExpect(jsonPath("$.date").value("2026-12-05"))
                .andExpect(jsonPath("$.featured").value(true))
                .andExpect(jsonPath("$.image").exists())
                .andExpect(jsonPath("$.imageCredit").exists());
        mockMvc.perform(get("/api/articles/1").header("Accept-Language", "en"))
                .andExpect(jsonPath("$.title")
                        .value("Kalush Honours 123 People and 26 Teams on International Volunteer Day"))
                .andExpect(jsonPath("$.category").value("Society"))
                .andExpect(jsonPath("$.author").value("Bugle Planet Newsroom"));
    }

    @Test
    void onlyTheFirstArticleIsFeatured() {
        List<Long> featured = jdbc.queryForList("SELECT id FROM articles WHERE id <= 16 AND featured", Long.class);

        assertThat(featured).containsExactly(1L);
    }

    @Test
    void theDemoNewsKeepTheOrderOfTheMock() {
        List<Long> newestFirst = jdbc.queryForList(
                "SELECT id FROM articles WHERE id <= 16 ORDER BY published_at DESC, id DESC", Long.class);

        assertThat(newestFirst).containsExactlyElementsOf(LongStream.rangeClosed(1, 16).boxed().toList());
    }

    @Test
    void theCategoriesFollowTheFrontendMock() {
        assertThat(codeOf(1)).isEqualTo("society");
        assertThat(codeOf(2)).isEqualTo("world");
        assertThat(codeOf(3)).isEqualTo("ecology");
        assertThat(codeOf(5)).isEqualTo("utilities");
        assertThat(codeOf(8)).isEqualTo("transport");
        assertThat(codeOf(11)).isEqualTo("emergencies");
        assertThat(codeOf(15)).isEqualTo("technology");
        assertThat(codeOf(16)).isEqualTo("infrastructure");
    }

    private String codeOf(long articleId) {
        return jdbc.queryForObject(
                "SELECT c.code FROM articles a JOIN categories c ON c.id = a.category_id WHERE a.id = ?",
                String.class, articleId);
    }

    @Test
    void theListContainsTheDemoNewsWithoutTheirFullText() throws Exception {
        mockMvc.perform(get("/api/articles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 16)].date").value("2026-11-09"))
                .andExpect(jsonPath("$[?(@.id == 16)].content").isEmpty());
    }

    @Test
    void newArticlesGetIdsAfterTheDemoNews() {
        Article article = new Article();
        article.setCategory(categories.findByCode("city").orElseThrow());
        article.addTranslation("uk", "Нова", "Опис", null, null);

        Article saved = articles.saveAndFlush(article);

        assertThat(saved.getId()).isGreaterThan(16L);
    }
}
