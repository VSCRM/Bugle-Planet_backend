package net.bugleplanet.backend.repository;

import net.bugleplanet.backend.entity.Article;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ArticleRepository extends JpaRepository<Article, Long> {}
