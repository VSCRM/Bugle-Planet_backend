package net.bugleplanet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.bugleplanet.backend.dto.UploadedImageResponse;
import net.bugleplanet.backend.entity.Image;
import net.bugleplanet.backend.error.ApiException;
import net.bugleplanet.backend.error.ErrorCode;
import net.bugleplanet.backend.repository.ImageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Log4j2
@Service
@RequiredArgsConstructor
public class ImageService {
    // The frontend shrinks pictures before sending (longer side 1280 px), so this is a generous ceiling
    public static final int MAX_BYTES = 8 * 1024 * 1024;
    private final ImageRepository images;
    private final ImageUrls urls;

    // canPublish: only a journalist or an administrator may upload article pictures; anyone signed in may upload their own profile photo
    @Transactional
    public UploadedImageResponse upload(Long userId, boolean canPublish, MultipartFile file, String kind) {
        if (!Image.KIND_ARTICLE.equals(kind) && !Image.KIND_AVATAR.equals(kind))
            throw new ApiException(ErrorCode.INVALID_INPUT, "kind must be \"article\" or \"avatar\"");
        if (Image.KIND_ARTICLE.equals(kind) && !canPublish)
            throw new ApiException(ErrorCode.FORBIDDEN, "Only journalists can upload article pictures");
        if (file.isEmpty())
            throw new ApiException(ErrorCode.INVALID_INPUT, "The file is empty");
        if (file.getSize() > MAX_BYTES)
            throw new ApiException(ErrorCode.IMAGE_SIZE, "The picture is larger than 8 MB");

        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new ApiException(ErrorCode.INVALID_INPUT, "The file could not be read");
        }
        String contentType = detectType(data);
        if (contentType == null)
            throw new ApiException(ErrorCode.IMAGE_TYPE, "Only JPEG, PNG and WebP pictures are accepted");

        Image image = new Image();
        image.setOwnerId(userId);
        image.setKind(kind);
        image.setContentType(contentType);
        image.setSizeBytes(data.length);
        image.setData(data);
        images.save(image);

        log.info("User id={} uploaded a {} picture id={} ({} bytes, {})", userId, kind, image.getId(), data.length, contentType);
        return new UploadedImageResponse(String.valueOf(image.getId()), urls.of(image.getId()));
    }

    @Transactional(readOnly = true)
    public Image read(Long id) {
        return images.findById(id).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Picture not found"));
    }

    // The type comes from the first bytes of the file. The name and the Content-Type the client sends are ignored:
    // they are easy to fake, and a file served with the wrong type is how a script gets run.
    // SVG, GIF and anything else are refused on purpose (an SVG can carry a script).
    static String detectType(byte[] d) {
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF)
            return "image/jpeg";
        if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G'
                && d[4] == 0x0D && d[5] == 0x0A && d[6] == 0x1A && d[7] == 0x0A)
            return "image/png";
        if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P')
            return "image/webp";
        return null;
    }
}
