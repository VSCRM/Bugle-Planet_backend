package net.bugleplanet.backend.repository;

import net.bugleplanet.backend.entity.Article;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ArticleRepository extends JpaRepository<Article, Long> {
    // One query for everything a card needs, so showing N articles is not N+1 queries
    @Query("""
            select a from Article a
            join fetch a.category
            left join fetch a.author
            left join fetch a.translations
            order by a.publishedAt desc, a.id desc
            """)
    List<Article> findAllForReading();

    @Query("""
            select a from Article a
            join fetch a.category
            left join fetch a.author
            left join fetch a.translations
            where a.id = :id
            """)
    Optional<Article> findForReading(@Param("id") Long id);

    // The same as findAllForReading, for the given articles only (the caller puts them in its own order)
    @Query("""
            select a from Article a
            join fetch a.category
            left join fetch a.author
            left join fetch a.translations
            where a.id in :ids
            """)
    List<Article> findAllForReadingByIds(@Param("ids") Collection<Long> ids);

    // A journalist's own news, newest first
    @Query("""
            select a from Article a
            join fetch a.category
            left join fetch a.translations
            where a.author.id = :authorId
            order by a.publishedAt desc, a.id desc
            """)
    List<Article> findAllByAuthorForReading(@Param("authorId") Long authorId);

    // One of the journalist's own articles; somebody else's article is "not found" for them
    @Query("""
            select a from Article a
            join fetch a.category
            left join fetch a.translations
            where a.id = :id and a.author.id = :authorId
            """)
    Optional<Article> findOwnForReading(@Param("id") Long id, @Param("authorId") Long authorId);

    // Every article that has an author, for the journalists' statistics
    @Query("""
            select a from Article a
            join fetch a.category
            left join fetch a.translations
            where a.author is not null
            order by a.publishedAt desc, a.id desc
            """)
    List<Article> findAllWithAuthor();

    boolean existsByImageId(Long imageId);

    boolean existsByImageIdAndIdNot(Long imageId, Long id);

    // Atomic in the database: two readers at once never lose a view. Returns 0 when there is no such article.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Article a set a.views = a.views + 1 where a.id = :id")
    int incrementViews(@Param("id") Long id);

    boolean existsByIdAndAuthorId(Long id, Long authorId);
}
