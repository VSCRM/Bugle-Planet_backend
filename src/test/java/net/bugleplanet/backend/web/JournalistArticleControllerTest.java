package net.bugleplanet.backend.web;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Article;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.ArticleRepository;
import net.bugleplanet.backend.repository.ImageRepository;
import net.bugleplanet.backend.repository.UserRepository;
import net.bugleplanet.backend.security.JwtService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class JournalistArticleControllerTest {
    private static final String BASE = "/api/journalist/articles";
    private static final String TITLE = "Новий заголовок новини";
    private static final String EXCERPT = "Короткий опис новини для перевірки";
    private static final String CONTENT = "Текст новини. ".repeat(20);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private ArticleRepository articles;

    @Autowired
    private ImageRepository images;

    @Autowired
    private JwtService jwtService;

    private User saveUser(String email, Role role, String fullName) {
        User user = new User();
        user.setEmail(email);
        user.setNickname(email.substring(0, email.indexOf('@')));
        user.setFullName(fullName);
        user.setRole(role);
        return users.saveAndFlush(user);
    }

    private User journalist() {
        return saveUser("olena@example.test", Role.JOURNALIST, "Олена Петренко");
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.issue(user);
    }

    private String json(String title, String category, String imageId, boolean rights) {
        return "{\"title\":\"" + title + "\",\"category\":\"" + category + "\",\"excerpt\":\"" + EXCERPT
                + "\",\"content\":\"" + CONTENT + "\""
                + (imageId == null ? "" : ",\"imageId\":\"" + imageId + "\",\"imageCredit\":\"Фото автора\"")
                + ",\"rightsConfirmed\":" + rights + "}";
    }

    private String json() {
        return json(TITLE, "Місто", null, false);
    }

    private ResultActions create(User user, String body) throws Exception {
        return mockMvc.perform(post(BASE).header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions update(User user, long id, String body) throws Exception {
        return mockMvc.perform(put(BASE + "/" + id).header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createdId(User user, String body) throws Exception {
        String response = create(user, body).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return Long.parseLong(response.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    private String uploadImage(User user, String kind) throws Exception {
        String body = mockMvc.perform(multipart("/api/images")
                        .file(new MockMultipartFile("file", "a.png", "image/png", ImageControllerTest.PNG))
                        .param("kind", kind)
                        .header("Authorization", bearer(user)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"id\":\"(\\d+)\".*", "$1");
    }

    @Test
    void onlyJournalistsCanUseIt() throws Exception {
        mockMvc.perform(get(BASE)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(BASE).header("Authorization", bearer(saveUser("reader@example.test", Role.USER, null))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("forbidden"));
        mockMvc.perform(get(BASE).header("Authorization", bearer(saveUser("admin@example.test", Role.ADMIN, null))))
                .andExpect(status().isForbidden());
    }

    @Test
    void createdNewsIsPublicWithTheJournalistAsAuthor() throws Exception {
        User user = journalist();

        long id = createdId(user, json());

        mockMvc.perform(get("/api/articles/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(TITLE))
                .andExpect(jsonPath("$.category").value("Місто"))
                .andExpect(jsonPath("$.author").value("Олена Петренко"))
                .andExpect(jsonPath("$.views").value(0))
                .andExpect(jsonPath("$.featured").value(false));
    }

    @Test
    void theAnswerOfCreateHasTheEditorShape() throws Exception {
        create(journalist(), json())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value(TITLE))
                .andExpect(jsonPath("$.category").value("Місто"))
                .andExpect(jsonPath("$.excerpt").value(EXCERPT))
                .andExpect(jsonPath("$.content").value(CONTENT.trim()))
                .andExpect(jsonPath("$.image").doesNotExist())
                .andExpect(jsonPath("$.imageId").doesNotExist());
    }

    @Test
    void theTextIsStoredInTheLanguageOfTheRequestAndTheEditorAlwaysGetsTheCategoryInUkrainian() throws Exception {
        User user = journalist();

        String response = mockMvc.perform(post(BASE).header("Authorization", bearer(user))
                        .header("Accept-Language", "en")
                        .contentType(MediaType.APPLICATION_JSON).content(json()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.category").value("Місто"))
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(response.replaceAll(".*\"id\":(\\d+).*", "$1"));

        // A reader of either language sees it; the category is translated for the English reader
        mockMvc.perform(get("/api/articles/" + id).header("Accept-Language", "en"))
                .andExpect(jsonPath("$.title").value(TITLE))
                .andExpect(jsonPath("$.category").value("City"));
        mockMvc.perform(get("/api/articles/" + id))
                .andExpect(jsonPath("$.title").value(TITLE));
    }

    @Test
    void invalidInputIsRefused() throws Exception {
        User user = journalist();

        create(user, json("abc", "Місто", null, false))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"))
                .andExpect(jsonPath("$.fieldErrors.title").exists());
        create(user, json(TITLE, "Не існує", null, false))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"));
        create(user, "{\"title\":\"" + TITLE + "\",\"category\":\"Місто\",\"excerpt\":\"коротко\",\"content\":\"x\"}")
                .andExpect(status().isBadRequest());
        create(user, json(TITLE, "Місто", null, false).replace(EXCERPT, "x".repeat(301)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void textThatIsTooShortOnceTheSpacesAreRemovedIsRefused() throws Exception {
        create(journalist(), json("   abc  ", "Місто", null, false)).andExpect(status().isBadRequest());
    }

    @Test
    void theListHoldsOnlyMyNewsNewestFirstWithTheViews() throws Exception {
        User olena = journalist();
        User ivan = saveUser("ivan@example.test", Role.JOURNALIST, "Іван Мельник");
        long first = createdId(olena, json("Перша новина про місто", "Місто", null, false));
        long second = createdId(olena, json("Друга новина про спорт", "Спорт", null, false));
        createdId(ivan, json("Новина Івана про місто", "Місто", null, false));
        Article firstArticle = articles.findById(first).orElseThrow();
        firstArticle.setPublishedAt(Instant.now().minusSeconds(3600));
        firstArticle.setViews(7);
        articles.saveAndFlush(firstArticle);

        mockMvc.perform(get(BASE).header("Authorization", bearer(olena)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value((int) second))
                .andExpect(jsonPath("$[0].title").value("Друга новина про спорт"))
                .andExpect(jsonPath("$[0].category").value("Спорт"))
                .andExpect(jsonPath("$[0].publishedAt").isString())
                .andExpect(jsonPath("$[1].id").value((int) first))
                .andExpect(jsonPath("$[1].views").value(7));
    }

    @Test
    void iCanLoadMyOwnNewsButNotSomebodyElses() throws Exception {
        User olena = journalist();
        User ivan = saveUser("ivan@example.test", Role.JOURNALIST, null);
        long id = createdId(olena, json());

        mockMvc.perform(get(BASE + "/" + id).header("Authorization", bearer(olena)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value((int) id))
                .andExpect(jsonPath("$.title").value(TITLE));
        // Somebody else's news looks exactly like a missing one
        mockMvc.perform(get(BASE + "/" + id).header("Authorization", bearer(ivan)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("article_not_found"));
        mockMvc.perform(get(BASE + "/999999999").header("Authorization", bearer(olena)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("article_not_found"));
    }

    @Test
    void updateChangesTheTextButKeepsTheDateAndTheViews() throws Exception {
        User user = journalist();
        long id = createdId(user, json());
        Article article = articles.findById(id).orElseThrow();
        article.setViews(5);
        Instant published = article.getPublishedAt();
        articles.saveAndFlush(article);

        update(user, id, json("Змінений заголовок новини", "Спорт", null, false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Змінений заголовок новини"))
                .andExpect(jsonPath("$.category").value("Спорт"));

        mockMvc.perform(get("/api/articles/" + id))
                .andExpect(jsonPath("$.title").value("Змінений заголовок новини"))
                .andExpect(jsonPath("$.views").value(5))
                .andExpect(jsonPath("$.author").value("Олена Петренко"));
        assertThat(articles.findById(id).orElseThrow().getPublishedAt()).isEqualTo(published);
    }

    @Test
    void iCannotChangeOrDeleteSomebodyElsesNews() throws Exception {
        User olena = journalist();
        User ivan = saveUser("ivan@example.test", Role.JOURNALIST, null);
        long id = createdId(olena, json());

        update(ivan, id, json("Чужий заголовок новини", "Місто", null, false)).andExpect(status().isNotFound());
        mockMvc.perform(delete(BASE + "/" + id).header("Authorization", bearer(ivan)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/articles/" + id)).andExpect(jsonPath("$.title").value(TITLE));
    }

    @Test
    void deletingRemovesTheNewsFromThePublicSite() throws Exception {
        User user = journalist();
        long id = createdId(user, json());

        mockMvc.perform(delete(BASE + "/" + id).header("Authorization", bearer(user)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/articles/" + id)).andExpect(status().isNotFound());
        mockMvc.perform(delete(BASE + "/" + id).header("Authorization", bearer(user)))
                .andExpect(status().isNotFound());
    }

    @Test
    void aPictureNeedsTheRightsToBeConfirmed() throws Exception {
        User user = journalist();
        String imageId = uploadImage(user, "article");

        create(user, json(TITLE, "Місто", imageId, false))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("rights_required"));
    }

    @Test
    void aNewsItemWithAPictureShowsItsAddressAndId() throws Exception {
        User user = journalist();
        String imageId = uploadImage(user, "article");

        long id = createdId(user, json(TITLE, "Місто", imageId, true));

        mockMvc.perform(get(BASE + "/" + id).header("Authorization", bearer(user)))
                .andExpect(jsonPath("$.imageId").value(imageId))
                .andExpect(jsonPath("$.image").value("http://localhost:8080/api/images/" + imageId))
                .andExpect(jsonPath("$.imageCredit").value("Фото автора"));
        mockMvc.perform(get("/api/articles/" + id))
                .andExpect(jsonPath("$.image").value("http://localhost:8080/api/images/" + imageId))
                .andExpect(jsonPath("$.imageCredit").value("Фото автора"));
    }

    @Test
    void onlyMyOwnArticlePictureCanBeUsedAndOnlyOnce() throws Exception {
        User olena = journalist();
        User ivan = saveUser("ivan@example.test", Role.JOURNALIST, null);
        String ivansPicture = uploadImage(ivan, "article");
        String avatar = uploadImage(olena, "avatar");
        String mine = uploadImage(olena, "article");

        create(olena, json(TITLE, "Місто", ivansPicture, true)).andExpect(status().isBadRequest());
        create(olena, json(TITLE, "Місто", avatar, true)).andExpect(status().isBadRequest());
        create(olena, json(TITLE, "Місто", "abc", true)).andExpect(status().isBadRequest());
        createdId(olena, json(TITLE, "Місто", mine, true));
        // The same picture on a second news item is refused
        create(olena, json("Інший заголовок новини", "Спорт", mine, true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"));
    }

    @Test
    void keepingTheSamePictureOnUpdateIsFine() throws Exception {
        User user = journalist();
        String imageId = uploadImage(user, "article");
        long id = createdId(user, json(TITLE, "Місто", imageId, true));

        update(user, id, json("Змінений заголовок новини", "Місто", imageId, true))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageId").value(imageId));
        assertThat(images.existsById(Long.valueOf(imageId))).isTrue();
    }

    @Test
    void replacingOrRemovingThePictureDeletesTheOldOne() throws Exception {
        User user = journalist();
        String first = uploadImage(user, "article");
        long id = createdId(user, json(TITLE, "Місто", first, true));
        String second = uploadImage(user, "article");

        update(user, id, json(TITLE, "Місто", second, true)).andExpect(status().isOk());
        assertThat(images.existsById(Long.valueOf(first))).isFalse();
        assertThat(images.existsById(Long.valueOf(second))).isTrue();

        update(user, id, json(TITLE, "Місто", null, false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageId").doesNotExist());
        assertThat(images.existsById(Long.valueOf(second))).isFalse();
    }

    @Test
    void deletingTheNewsDeletesItsPicture() throws Exception {
        User user = journalist();
        String imageId = uploadImage(user, "article");
        long id = createdId(user, json(TITLE, "Місто", imageId, true));

        mockMvc.perform(delete(BASE + "/" + id).header("Authorization", bearer(user)))
                .andExpect(status().isNoContent());

        assertThat(images.existsById(Long.valueOf(imageId))).isFalse();
    }
}
