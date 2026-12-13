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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class ImageControllerTest {
    // A real 1x1 PNG
    static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F', 0};
    static final byte[] WEBP = {'R', 'I', 'F', 'F', 4, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '};

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private ArticleRepository articles;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private JwtService jwtService;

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

    private org.springframework.test.web.servlet.ResultActions upload(User user, byte[] bytes, String name,
                                                                      String claimedType, String kind) throws Exception {
        var request = multipart("/api/images").file(new MockMultipartFile("file", name, claimedType, bytes));
        if (kind != null)
            request.param("kind", kind);
        if (user != null)
            request.header("Authorization", bearer(user));
        return mockMvc.perform(request);
    }

    private String idOf(MvcResult result) throws Exception {
        String body = result.getResponse().getContentAsString();
        return body.replaceAll(".*\"id\":\"(\\d+)\".*", "$1");
    }

    @Test
    void uploadingNeedsASignedInUser() throws Exception {
        upload(null, PNG, "a.png", "image/png", "avatar").andExpect(status().isUnauthorized());
    }

    @Test
    void anyUserCanUploadAnAvatarAndGetsTheIdAndAnAbsoluteAddress() throws Exception {
        User user = saveUser("reader@example.test", Role.USER);

        MvcResult result = upload(user, PNG, "me.png", "image/png", "avatar")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isString())
                .andReturn();

        String id = idOf(result);
        assertThat(result.getResponse().getContentAsString())
                .contains("\"url\":\"http://localhost:8080/api/images/" + id + "\"");
    }

    @Test
    void anArticlePictureNeedsAJournalistOrAnAdministrator() throws Exception {
        upload(saveUser("reader@example.test", Role.USER), PNG, "a.png", "image/png", "article")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("forbidden"));
        upload(saveUser("journalist@example.test", Role.JOURNALIST), PNG, "a.png", "image/png", "article")
                .andExpect(status().isCreated());
        upload(saveUser("admin@example.test", Role.ADMIN), PNG, "a.png", "image/png", "article")
                .andExpect(status().isCreated());
    }

    @Test
    void aPictureIsPublicAndServedWithItsBytesAndALongCache() throws Exception {
        User user = saveUser("journalist@example.test", Role.JOURNALIST);
        String id = idOf(upload(user, PNG, "a.png", "image/png", "article").andReturn());

        MvcResult result = mockMvc.perform(get("/api/images/" + id))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("max-age=31536000")))
                .andReturn();

        assertThat(result.getResponse().getContentAsByteArray()).isEqualTo(PNG);
    }

    @Test
    void jpegAndWebpAreAccepted() throws Exception {
        User user = saveUser("reader@example.test", Role.USER);

        String jpeg = idOf(upload(user, JPEG, "a.jpg", "image/jpeg", "avatar").andExpect(status().isCreated()).andReturn());
        String webp = idOf(upload(user, WEBP, "a.webp", "image/webp", "avatar").andExpect(status().isCreated()).andReturn());

        mockMvc.perform(get("/api/images/" + jpeg)).andExpect(header().string("Content-Type", "image/jpeg"));
        mockMvc.perform(get("/api/images/" + webp)).andExpect(header().string("Content-Type", "image/webp"));
    }

    @Test
    void theTypeComesFromTheBytesNotFromWhatTheClientClaims() throws Exception {
        User user = saveUser("reader@example.test", Role.USER);

        String id = idOf(upload(user, PNG, "photo.jpg", "image/jpeg", "avatar").andReturn());

        mockMvc.perform(get("/api/images/" + id)).andExpect(header().string("Content-Type", "image/png"));
    }

    @Test
    void aFileThatIsNotAPictureIsRefusedWhateverItClaims() throws Exception {
        User user = saveUser("reader@example.test", Role.USER);

        upload(user, "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8), "a.png", "image/png", "avatar")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("image_type"));
    }

    @Test
    void anSvgIsRefusedBecauseItCanCarryAScript() throws Exception {
        User user = saveUser("reader@example.test", Role.USER);
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>"
                .getBytes(StandardCharsets.UTF_8);

        upload(user, svg, "a.svg", "image/svg+xml", "avatar")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("image_type"));
    }

    @Test
    void aPictureOverEightMegabytesIsTooLarge() throws Exception {
        User user = saveUser("reader@example.test", Role.USER);
        byte[] big = new byte[8 * 1024 * 1024 + 1];
        System.arraycopy(PNG, 0, big, 0, PNG.length);

        upload(user, big, "big.png", "image/png", "avatar")
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("image_size"));
    }

    @Test
    void anEmptyFileAndABadKindAreInvalidInput() throws Exception {
        User user = saveUser("reader@example.test", Role.USER);

        upload(user, new byte[0], "a.png", "image/png", "avatar")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"));
        upload(user, PNG, "a.png", "image/png", "banner")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"));
        upload(user, PNG, "a.png", "image/png", null)
                .andExpect(status().isBadRequest());
    }

    @Test
    void anUnknownPictureIsNotFound() throws Exception {
        mockMvc.perform(get("/api/images/999999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("not_found"));
    }

    @Test
    void anArticleShowsItsUploadedPictureAndOtherwiseTheOldAddress() throws Exception {
        User journalist = saveUser("journalist@example.test", Role.JOURNALIST);
        String imageId = idOf(upload(journalist, PNG, "a.png", "image/png", "article").andReturn());

        Article withUpload = newArticle();
        withUpload.setImageId(Long.valueOf(imageId));
        withUpload.setImageUrl("https://example.test/old.jpg");
        articles.saveAndFlush(withUpload);
        Article withAddress = newArticle();
        withAddress.setImageUrl("https://example.test/old.jpg");
        articles.saveAndFlush(withAddress);

        mockMvc.perform(get("/api/articles/" + withUpload.getId()))
                .andExpect(jsonPath("$.image").value("http://localhost:8080/api/images/" + imageId));
        mockMvc.perform(get("/api/articles/" + withAddress.getId()))
                .andExpect(jsonPath("$.image").value("https://example.test/old.jpg"));
    }

    private Article newArticle() {
        Article article = new Article();
        article.setCategory(categories.findByCode("city").orElseThrow());
        article.setPublishedAt(Instant.parse("2099-06-01T10:00:00Z"));
        article.addTranslation("uk", "Заголовок", "Опис", "Текст", "Автор");
        return article;
    }
}
