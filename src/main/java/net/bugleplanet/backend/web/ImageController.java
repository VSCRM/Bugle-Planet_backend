package net.bugleplanet.backend.web;

import lombok.RequiredArgsConstructor;
import net.bugleplanet.backend.dto.UploadedImageResponse;
import net.bugleplanet.backend.entity.Image;
import net.bugleplanet.backend.service.ImageService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.bind.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

@RestController
@RequestMapping("/api/images")
@RequiredArgsConstructor
public class ImageController {
    private final ImageService imageService;

    // multipart/form-data: "file" and "kind" ("article" or "avatar")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public UploadedImageResponse upload(@AuthenticationPrincipal Jwt jwt, Authentication authentication,
                                        @RequestParam("file") MultipartFile file,
                                        @RequestParam("kind") String kind) {
        boolean canPublish = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_JOURNALIST".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
        return imageService.upload(Long.valueOf(jwt.getSubject()), canPublish, file, kind);
    }

    // Public: an <img> tag cannot send a token. A picture never changes once stored, so it is cached for a year.
    @GetMapping("/{id}")
    public ResponseEntity<byte[]> get(@PathVariable Long id) {
        Image image = imageService.read(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                // The browser must not guess another type from the content
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .body(image.getData());
    }
}
