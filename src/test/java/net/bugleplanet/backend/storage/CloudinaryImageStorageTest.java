package net.bugleplanet.backend.storage;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CloudinaryImageStorageTest {
    private static final String URL = "cloudinary://123456:s3cr3t-value@democloud";

    @Test
    void theAddressOfAPictureIsKnownFromItsIdAlone() {
        CloudinaryImageStorage storage = new CloudinaryImageStorage(URL, "bugle-planet");

        assertThat(storage.url(42L)).isEqualTo("https://res.cloudinary.com/democloud/image/upload/bugle-planet/42");
    }

    @Test
    void theFolderIsTidiedUpAndDefaultsWhenEmpty() {
        assertThat(new CloudinaryImageStorage(URL, " /dev/pics/ ").url(1L))
                .isEqualTo("https://res.cloudinary.com/democloud/image/upload/dev/pics/1");
        assertThat(new CloudinaryImageStorage(URL, "  ").url(1L))
                .isEqualTo("https://res.cloudinary.com/democloud/image/upload/bugle-planet/1");
    }

    @Test
    void aMissingUrlIsReportedByName() {
        assertThatThrownBy(() -> new CloudinaryImageStorage("  ", "bugle-planet"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("CLOUDINARY_URL");
    }

    @Test
    void aMalformedUrlIsReportedWithoutRepeatingTheSecret() {
        assertThatThrownBy(() -> new CloudinaryImageStorage("cloudinary://justone@", "bugle-planet"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("CLOUDINARY_URL")
                .hasMessageNotContaining("justone");
        assertThatThrownBy(() -> new CloudinaryImageStorage("https://democloud.example/s3cr3t-value", "bugle-planet"))
                .isInstanceOf(IllegalStateException.class).hasMessageNotContaining("s3cr3t-value");
    }
}
