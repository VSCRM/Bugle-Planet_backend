package net.bugleplanet.backend.repository;

import net.bugleplanet.backend.entity.Image;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImageRepository extends JpaRepository<Image, Long> {
    // Does this user own a picture of this kind (used to check the id a profile points at)
    boolean existsByIdAndKindAndOwnerId(Long id, String kind, Long ownerId);
}
