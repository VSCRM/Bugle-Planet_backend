package net.bugleplanet.backend.repository;

import jakarta.persistence.EntityManager;
import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Article;
import net.bugleplanet.backend.entity.Category;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class ArticleRepositoryTest {
    @Autowired
    private ArticleRepository articles;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private EntityManager em;

    @Autowired
    private JdbcTemplate jdbc;

    private Article newArticle() {
        Article article = new Article();
        article.setCategory(categories.findByCode("city").orElseThrow());
        article.addTranslation("uk", "Заголовок", "Короткий опис", "Текст", "Марія Коваль");
        article.addTranslation("en", "Title", "Short summary", "Body", "Maria Koval");
        return article;
    }

    private Article saveAndReload(Article article) {
        articles.saveAndFlush(article);
        em.clear();
        return articles.findById(article.getId()).orElseThrow();
    }

    @Test
    void theCategoriesAreSeededInOrderWithBothLanguages() {
        var all = categories.findAllByOrderBySortOrderAsc();

        assertThat(all).hasSize(26);
        assertThat(all).extracting(Category::getCode).startsWith("city", "politics", "society")
                .contains("science", "technology", "auto", "religion").doesNotHaveDuplicates();
        assertThat(all).allSatisfy(category -> {
            assertThat(category.getNameUk()).isNotBlank();
            assertThat(category.getNameEn()).isNotBlank();
        });
        Category health = categories.findByCode("health").orElseThrow();
        assertThat(health.nameFor("uk")).isEqualTo("Здоров'я");
        assertThat(health.nameFor("en")).isEqualTo("Health");
        assertThat(health.nameFor("de")).isEqualTo("Здоров'я");
    }

    @Test
    void anArticleIsStoredWithItsTranslationsAndDefaults() {
        Article found = saveAndReload(newArticle());

        assertThat(found.getViews()).isZero();
        assertThat(found.isFeatured()).isFalse();
        assertThat(found.getAuthor()).isNull();
        assertThat(found.getPublishedAt()).isNotNull();
        assertThat(found.getTranslations()).hasSize(2);
        assertThat(found.translationFor("en").getTitle()).isEqualTo("Title");
        assertThat(found.translationFor("uk").getAuthorName()).isEqualTo("Марія Коваль");
    }

    @Test
    void aMissingLanguageFallsBackToUkrainianThenToAnythingThatExists() {
        Article both = saveAndReload(newArticle());
        assertThat(both.translationFor("de").getId().getLocale()).isEqualTo("uk");

        Article onlyEnglish = new Article();
        onlyEnglish.setCategory(categories.findByCode("sports").orElseThrow());
        onlyEnglish.addTranslation("en", "Only English", "Summary", null, null);
        Article found = saveAndReload(onlyEnglish);
        assertThat(found.translationFor("uk").getTitle()).isEqualTo("Only English");
    }

    @Test
    void deletingAnArticleDeletesItsTranslations() {
        Article saved = articles.saveAndFlush(newArticle());
        Long id = saved.getId();

        articles.delete(saved);
        articles.flush();

        Integer left = jdbc.queryForObject("SELECT count(*) FROM article_translations WHERE article_id = ?",
                Integer.class, id);
        assertThat(left).isZero();
    }

    @Test
    void oneTranslationPerLanguage() {
        Article saved = articles.saveAndFlush(newArticle());

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO article_translations (article_id, locale, title, excerpt) VALUES (?, 'uk', 'x', 'y')",
                saved.getId())).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void onlyUkrainianAndEnglishAreAllowed() {
        Article saved = articles.saveAndFlush(newArticle());

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO article_translations (article_id, locale, title, excerpt) VALUES (?, 'de', 'x', 'y')",
                saved.getId())).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aSourceLinkMustBeHttpOrHttps() {
        Article article = newArticle();
        article.setSourceUrl("javascript:alert(1)");

        assertThatThrownBy(() -> articles.saveAndFlush(article)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void anHttpsSourceLinkIsAccepted() {
        Article article = newArticle();
        article.setSourceName("Example News");
        article.setSourceUrl("https://example.test/news/1");

        Article found = saveAndReload(article);

        assertThat(found.getSourceUrl()).isEqualTo("https://example.test/news/1");
    }

    @Test
    void negativeViewsAreRejected() {
        Article article = newArticle();
        article.setViews(-1);

        assertThatThrownBy(() -> articles.saveAndFlush(article)).isInstanceOf(DataIntegrityViolationException.class);
    }
}
