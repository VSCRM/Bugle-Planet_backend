package net.bugleplanet.backend.service;

import net.bugleplanet.backend.storage.ImageStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;

// The address of a stored picture as the browser must use it. With an object storage (IMAGE_STORAGE=cloudinary) it is the address of the picture there.
// Otherwise it is this backend: the frontend is on another origin, so the address is absolute, and app.public-base-url is where the browser reaches THIS backend (not the frontend).
@Component
public class ImageUrls {
    private final String base;
    private final Optional<ImageStorage> storage;

    public ImageUrls(@Value("${app.public-base-url}") String publicBaseUrl, Optional<ImageStorage> storage) {
        this.base = publicBaseUrl.endsWith("/") ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1): publicBaseUrl;
        this.storage = storage;
    }

    // null stays null: no picture, no address
    public String of(Long imageId) {
        if (imageId == null)
            return null;
        return storage.map(s -> s.url(imageId)).orElseGet(() -> base + "/api/images/" + imageId);
    }
}
