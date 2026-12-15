package net.bugleplanet.backend.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// IMAGE_STORAGE=cloudinary: pictures live in a Cloudinary account (the free plan is enough), so the browser loads them straight from Cloudinary's CDN.
// They survive a redeploy of the backend and do not fill the database.
// The public id is "<folder>/<image id>", so the address of a picture is known from its id alone.
@Component
@ConditionalOnProperty(name = "app.images.storage", havingValue = "cloudinary")
public class CloudinaryImageStorage implements ImageStorage {
    // CLOUDINARY_URL as the Cloudinary dashboard shows it: cloudinary://<api key>:<api secret>@<cloud name>
    private static final Pattern CLOUDINARY_URL = Pattern.compile("^cloudinary://([^:@/\\s]+):([^@/\\s]+)@([^/?#\\s]+)/?$");
    private static final String DELIVERY = "https://res.cloudinary.com/";

    private final CloudinaryClient client;
    private final String cloudName;
    private final String folder;

    public CloudinaryImageStorage(@Value("${app.images.cloudinary.url:}") String cloudinaryUrl,
                                  @Value("${app.images.cloudinary.folder:bugle-planet}") String folder) {
        if (cloudinaryUrl.isBlank())
            throw new IllegalStateException("IMAGE_STORAGE=cloudinary needs CLOUDINARY_URL "
                    + "(cloudinary://<api key>:<api secret>@<cloud name>)");
        Matcher matcher = CLOUDINARY_URL.matcher(cloudinaryUrl.trim());
        // The message never repeats the value: it contains the secret
        if (!matcher.matches())
            throw new IllegalStateException("CLOUDINARY_URL must look like cloudinary://<api key>:<api secret>@<cloud name>");

        this.cloudName = matcher.group(3);
        this.client = new CloudinaryClient(cloudName, matcher.group(1), matcher.group(2));
        String trimmed = folder.trim().replaceAll("^/+|/+$", "");
        this.folder = trimmed.isEmpty() ? "bugle-planet": trimmed;
    }

    @Override
    public void put(Long imageId, byte[] data, String contentType) {
        client.upload(publicId(imageId), data, contentType);
    }

    @Override
    public void delete(Long imageId) {
        client.destroy(publicId(imageId));
    }

    // No extension: Cloudinary delivers the picture in the format it was uploaded in
    @Override
    public String url(Long imageId) {
        return DELIVERY + cloudName + "/image/upload/" + publicId(imageId);
    }

    private String publicId(Long imageId) {
        return folder + "/" + imageId;
    }
}
