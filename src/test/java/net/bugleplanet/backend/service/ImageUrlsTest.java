package net.bugleplanet.backend.service;

import net.bugleplanet.backend.storage.ImageStorage;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ImageUrlsTest {
    private static final ImageStorage STORAGE = new ImageStorage() {
        @Override
        public void put(Long imageId, byte[] data, String contentType) {
        }

        @Override
        public void delete(Long imageId) {
        }

        @Override
        public String url(Long imageId) {
            return "https://res.cloudinary.com/demo/image/upload/bugle-planet/" + imageId;
        }
    };

    @Test
    void withoutAnObjectStorageThePictureComesFromThisBackend() {
        ImageUrls urls = new ImageUrls("https://api.example.test/", Optional.empty());

        assertThat(urls.of(7L)).isEqualTo("https://api.example.test/api/images/7");
    }

    @Test
    void withAnObjectStorageThePictureComesFromTheStorage() {
        ImageUrls urls = new ImageUrls("https://api.example.test", Optional.of(STORAGE));

        assertThat(urls.of(7L)).isEqualTo("https://res.cloudinary.com/demo/image/upload/bugle-planet/7");
    }

    @Test
    void noPictureMeansNoAddress() {
        assertThat(new ImageUrls("https://api.example.test", Optional.empty()).of(null)).isNull();
        assertThat(new ImageUrls("https://api.example.test", Optional.of(STORAGE)).of(null)).isNull();
    }
}
