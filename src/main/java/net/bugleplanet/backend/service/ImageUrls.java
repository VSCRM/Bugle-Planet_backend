package net.bugleplanet.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// The address of a stored picture as the browser must use it. The frontend is on another origin, so the address
// is absolute: app.public-base-url is where the browser reaches THIS backend (not the frontend).
@Component
public class ImageUrls {
    private final String base;

    public ImageUrls(@Value("${app.public-base-url}") String publicBaseUrl) {
        this.base = publicBaseUrl.endsWith("/") ? publicBaseUrl.substring(0, publicBaseUrl.length() -1) : publicBaseUrl;
    }

    // null stays null: no picture, no address
    public String of(Long imageId) {
        return imageId == null ? null : base + "/api/images/" + imageId;
    }
}
