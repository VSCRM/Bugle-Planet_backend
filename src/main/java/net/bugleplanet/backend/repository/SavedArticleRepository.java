package net.bugleplanet.backend.repository;

import net.bugleplanet.backend.entity.SavedArticle;
import net.bugleplanet.backend.entity.SavedArticleId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SavedArticleRepository extends JpaRepository<SavedArticle, SavedArticleId> {
    // Saving twice is not an error and does not move the article up the list: the second insert does nothing.
    // Returns 1 when the row was added, 0 when it was already there.
    // clock_timestamp(), not now(): now() is the start of the transaction, so two saves in one transaction
    // would get the same time and the order of the list would not follow the order of saving.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "insert into saved_articles (user_id, article_id, saved_at) "
            + "values (:userId, :articleId, clock_timestamp()) on conflict do nothing", nativeQuery = true)
    int saveIfAbsent(@Param("userId") Long userId, @Param("articleId") Long articleId);

    // Returns 0 when it was not saved
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from SavedArticle s where s.id.userId = :userId and s.id.articleId = :articleId")
    int remove(@Param("userId") Long userId, @Param("articleId") Long articleId);

    // Newest saved first
    @Query("select s.id.articleId from SavedArticle s where s.id.userId = :userId "
            + "order by s.savedAt desc, s.id.articleId desc")
    List<Long> articleIdsOf(@Param("userId") Long userId);
}
