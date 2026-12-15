package net.bugleplanet.backend.web;

import net.bugleplanet.backend.TestcontainersConfiguration;
import net.bugleplanet.backend.entity.Image;
import net.bugleplanet.backend.repository.ImageRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// The default: IMAGE_STORAGE=database, no object storage
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class ImageDatabaseStorageTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ImageRepository images;

    @Test
    void aPictureWithoutBytesAndWithoutAStorageIsNotFound() throws Exception {
        // What a database looks like after switching from IMAGE_STORAGE=cloudinary back to "database"
        Image image = new Image();
        image.setKind(Image.KIND_AVATAR);
        image.setContentType("image/png");
        image.setSizeBytes(10);
        images.saveAndFlush(image);

        mockMvc.perform(get("/api/images/" + image.getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("not_found"));
    }
}
