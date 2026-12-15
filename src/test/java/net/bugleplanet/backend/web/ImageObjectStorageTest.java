package net.bugleplanet.backend.web;

import com.jayway.jsonpath.JsonPath;
import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Image;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import net.bugleplanet.backend.repository.ImageRepository;
import net.bugleplanet.backend.repository.UserRepository;
import net.bugleplanet.backend.security.JwtService;
import net.bugleplanet.backend.service.ImageMigration;
import net.bugleplanet.backend.service.ImageService;
import net.bugleplanet.backend.storage.ImageStorage;
import net.bugleplanet.backend.storage.StorageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// The application with an object storage (IMAGE_STORAGE=cloudinary), the storage itself replaced by one in memory
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import({TestcontainersConfiguration.class, ImageObjectStorageTest.FakeStorageConfig.class})
class ImageObjectStorageTest {
    static class FakeImageStorage implements ImageStorage {
        final Map<Long, byte[]> objects = new ConcurrentHashMap<>();
        final Map<Long, String> types = new ConcurrentHashMap<>();
        volatile boolean failPuts;

        @Override
        public void put(Long imageId, byte[] data, String contentType) {
            if (failPuts)
                throw new StorageException("the storage is down");
            objects.put(imageId, data);
            types.put(imageId, contentType);
        }

        @Override
        public void delete(Long imageId) {
            objects.remove(imageId);
            types.remove(imageId);
        }

        @Override
        public String url(Long imageId) {
            return "https://img.example.test/images/" + imageId;
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeStorageConfig {
        @Bean
        FakeImageStorage fakeImageStorage() {
            return new FakeImageStorage();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private ImageRepository images;

    @Autowired
    private ImageService imageService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private FakeImageStorage storage;

    @BeforeEach
    void emptyStorage() {
        storage.objects.clear();
        storage.types.clear();
        storage.failPuts = false;
    }

    private User saveUser(String email, Role role) {
        User user = new User();
        user.setEmail(email);
        user.setNickname(email.substring(0, email.indexOf('@')));
        user.setRole(role);
        return users.saveAndFlush(user);
    }

    private ResultActions upload(User user, String kind) throws Exception {
        return mockMvc.perform(multipart("/api/images")
                .file(new MockMultipartFile("file", "a.png", "image/png", ImageControllerTest.PNG))
                .param("kind", kind)
                .header("Authorization", "Bearer " + jwtService.issue(user)));
    }

    private Image saveImageWithBytes() {
        Image image = new Image();
        image.setKind(Image.KIND_AVATAR);
        image.setContentType("image/png");
        image.setSizeBytes(ImageControllerTest.PNG.length);
        image.setData(ImageControllerTest.PNG);
        return images.saveAndFlush(image);
    }

    @Test
    void anUploadGoesToTheStorageAndNotToTheDatabase() throws Exception {
        User journalist = saveUser("olena@example.test", Role.JOURNALIST);

        String body = upload(journalist, "article").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        long id = Long.parseLong(JsonPath.read(body, "$.id"));
        assertThat((String) JsonPath.read(body, "$.url")).isEqualTo("https://img.example.test/images/" + id);
        assertThat(storage.objects.get(id)).isEqualTo(ImageControllerTest.PNG);
        assertThat(storage.types.get(id)).isEqualTo("image/png");
        Image row = images.findById(id).orElseThrow();
        assertThat(row.getData()).isNull();
        assertThat(row.getSizeBytes()).isEqualTo(ImageControllerTest.PNG.length);
        assertThat(row.getContentType()).isEqualTo("image/png");
    }

    @Test
    void theAddressOnThisBackendSendsTheBrowserToTheStorage() throws Exception {
        User reader = saveUser("reader@example.test", Role.USER);
        String body = upload(reader, "avatar").andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");

        mockMvc.perform(get("/api/images/" + id))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://img.example.test/images/" + id));
    }

    @Test
    void aStorageFailureFailsTheUploadAndStoresNothing() throws Exception {
        User reader = saveUser("reader@example.test", Role.USER);
        storage.failPuts = true;

        upload(reader, "avatar")
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("internal_error"));

        assertThat(storage.objects).isEmpty();
    }

    @Test
    void anObjectIsDeletedOnlyAfterTheDeletionIsCommitted() throws Exception {
        User reader = saveUser("reader@example.test", Role.USER);
        String body = upload(reader, "avatar").andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(JsonPath.read(body, "$.id"));

        imageService.delete(id);

        assertThat(images.existsById(id)).isFalse();
        // Not yet: if the transaction were rolled back the picture would have to stay
        assertThat(storage.objects).containsKey(id);
        // The commit
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertThat(storage.objects).doesNotContainKey(id);
    }

    @Test
    void picturesStillInTheDatabaseAreMovedToTheStorage() {
        Image image = saveImageWithBytes();
        ImageMigration migration = new ImageMigration(images, storage, transactionTemplate);

        assertThat(migration.migrateAll()).isEqualTo(1);

        assertThat(storage.objects.get(image.getId())).isEqualTo(ImageControllerTest.PNG);
        assertThat(storage.types.get(image.getId())).isEqualTo("image/png");
        assertThat(images.findById(image.getId()).orElseThrow().getData()).isNull();
        // Nothing is left to move
        assertThat(migration.migrateAll()).isZero();
    }

    @Test
    void aPictureThatCannotBeMovedKeepsItsBytes() {
        Image image = saveImageWithBytes();
        storage.failPuts = true;

        assertThat(new ImageMigration(images, storage, transactionTemplate).migrateAll()).isZero();

        assertThat(images.findById(image.getId()).orElseThrow().getData()).isEqualTo(ImageControllerTest.PNG);
    }
}
