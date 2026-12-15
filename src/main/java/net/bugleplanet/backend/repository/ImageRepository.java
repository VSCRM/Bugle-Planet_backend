package net.bugleplanet.backend.repository;

import net.bugleplanet.backend.entity.Image;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ImageRepository extends JpaRepository<Image, Long> {
    // Does this user own a picture of this kind (used to check the id a profile points at)
    boolean existsByIdAndKindAndOwnerId(Long id, String kind, Long ownerId);

    // Pictures whose bytes are still in the database (to be moved to the object storage)
    @Query("select i.id from Image i where i.data is not null order by i.id")
    List<Long> findIdsStoredInDatabase();
}
