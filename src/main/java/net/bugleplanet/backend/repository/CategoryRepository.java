package net.bugleplanet.backend.repository;

import net.bugleplanet.backend.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    Optional<Category> findByCode(String code);

    // The editor sends the Ukrainian name of the category
    Optional<Category> findByNameUk(String nameUk);

    List<Category> findAllByOrderBySortOrderAsc();
}
