package net.bugleplanet.backend.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import net.bugleplanet.backend.entity.Image;
import net.bugleplanet.backend.repository.ImageRepository;
import net.bugleplanet.backend.storage.ImageStorage;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

// With IMAGE_STORAGE=cloudinary: pictures uploaded earlier, while the bytes were still kept in the database, are copied to
// the object storage and their bytes removed from the database. Every start does it again for what is left, so
// switching from "database" to "cloudinary" loses nothing, and a failure (the storage is unreachable) only postpones it.
@Log4j2
@Component
@ConditionalOnProperty(name = "app.images.storage", havingValue = "cloudinary")
@RequiredArgsConstructor
public class ImageMigration implements ApplicationRunner {
    private final ImageRepository images;
    private final ImageStorage storage;
    private final TransactionTemplate transaction;

    @Override
    public void run(ApplicationArguments args) {
        int moved = migrateAll();
        if (moved > 0)
            log.info("Moved {} pictures from the database to the object storage", moved);
    }

    // Returns how many pictures were moved. One picture per transaction: a failure keeps the others moved.
    public int migrateAll() {
        int moved = 0;
        for (Long id : images.findIdsStoredInDatabase()) {
            try {
                Boolean done = transaction.execute(status -> move(id));
                if (Boolean.TRUE.equals(done))
                    moved++;
            } catch (RuntimeException e) {
                log.warn("Could not move picture id={} to the object storage, it stays in the database: {}", id, e.getMessage());
            }
        }
        return moved;
    }

    private boolean move(Long id) {
        Image image = images.findById(id).orElse(null);
        if (image == null || image.getData() == null)
            return false;
        // First the copy, then the removal of the bytes: when the copy fails, the transaction ends with the bytes intact
        storage.put(id, image.getData(), image.getContentType());
        image.setData(null);
        return true;
    }
}
