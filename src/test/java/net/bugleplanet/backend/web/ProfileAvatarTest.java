package net.bugleplanet.backend.web;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class ProfileAvatarTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private ImageRepository images;

    @Autowired
    private JwtService jwtService;

    private User saveUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setNickname(email.substring(0, email.indexOf('@')));
        user.setRole(Role.JOURNALIST);
        return users.saveAndFlush(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.issue(user);
    }

    private String upload(User user, String kind) throws Exception {
        String body = mockMvc.perform(multipart("/api/images")
                        .file(new MockMultipartFile("file", "a.png", "image/png", ImageControllerTest.PNG))
                        .param("kind", kind)
                        .header("Authorization", bearer(user)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return body.replaceAll(".*\"id\":\"(\\d+)\".*", "$1");
    }

    private ResultActions update(User user, String json) throws Exception {
        return mockMvc.perform(put("/api/users/me").header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void theProfilePointsAtAnUploadedAvatarAndShowsItsAddress() throws Exception {
        User user = saveUser("olena@example.test");
        String id = upload(user, "avatar");

        update(user, "{\"avatarImageId\":\"" + id + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar").value("http://localhost:8080/api/images/" + id));

        mockMvc.perform(get("/api/auth/me").header("Authorization", bearer(user)))
                .andExpect(jsonPath("$.avatar").value("http://localhost:8080/api/images/" + id));
    }

    @Test
    void aPictureOfAnotherUserCannotBeUsed() throws Exception {
        User owner = saveUser("owner@example.test");
        User other = saveUser("other@example.test");
        String id = upload(owner, "avatar");

        update(other, "{\"avatarImageId\":\"" + id + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_input"));
    }

    @Test
    void anArticlePictureIsNotAnAvatar() throws Exception {
        User user = saveUser("olena@example.test");
        String id = upload(user, "article");

        update(user, "{\"avatarImageId\":\"" + id + "\"}").andExpect(status().isBadRequest());
    }

    @Test
    void anUnknownOrBrokenIdIsRefused() throws Exception {
        User user = saveUser("olena@example.test");

        update(user, "{\"avatarImageId\":\"999999999\"}").andExpect(status().isBadRequest());
        update(user, "{\"avatarImageId\":\"abc\"}").andExpect(status().isBadRequest());
    }

    @Test
    void anEmptyIdRemovesThePhotoAndLeavesNoOrphanBehind() throws Exception {
        User user = saveUser("olena@example.test");
        String id = upload(user, "avatar");
        update(user, "{\"avatarImageId\":\"" + id + "\"}").andExpect(status().isOk());

        update(user, "{\"avatarImageId\":\"\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar").doesNotExist());

        assertThat(images.existsById(Long.valueOf(id))).isFalse();
    }

    @Test
    void replacingThePhotoDeletesTheOldPicture() throws Exception {
        User user = saveUser("olena@example.test");
        String first = upload(user, "avatar");
        update(user, "{\"avatarImageId\":\"" + first + "\"}").andExpect(status().isOk());
        String second = upload(user, "avatar");

        update(user, "{\"avatarImageId\":\"" + second + "\"}")
                .andExpect(jsonPath("$.avatar").value("http://localhost:8080/api/images/" + second));

        assertThat(images.existsById(Long.valueOf(first))).isFalse();
        assertThat(images.existsById(Long.valueOf(second))).isTrue();
    }

    @Test
    void otherProfileChangesLeaveThePhotoAlone() throws Exception {
        User user = saveUser("olena@example.test");
        String id = upload(user, "avatar");
        update(user, "{\"avatarImageId\":\"" + id + "\"}").andExpect(status().isOk());

        update(user, "{\"nickname\":\"Олена\"}")
                .andExpect(jsonPath("$.avatar").value("http://localhost:8080/api/images/" + id));
    }
}
