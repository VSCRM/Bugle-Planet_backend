package net.bugleplanet.backend.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;

@Tag(name = "Images",
        description = "Pictures for news and avatars, stored in the database (jpeg, png, webp, up to 8 MB)")
@RestController
@RequestMapping("/api/images")
@RequiredArgsConstructor
public class ImageController {
    private final ImageService imageService;

    @Operation(summary = "Upload a picture",
            description = "multipart/form-data with the fields file and kind (article or avatar). Pictures for news need the journalist or administrator role. Returns the id and the absolute URL.")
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
    @SecurityRequirements
    @Operation(summary = "The picture itself", description = "Public, because an img tag cannot send a token.")
    @ApiResponse(responseCode = "200",
            content = @Content(mediaType = "image/*", schema = @Schema(type = "string", format = "binary")))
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
