package net.bugleplanet.backend.repository;

import jakarta.persistence.LockModeType;
import net.bugleplanet.backend.entity.Role;
import net.bugleplanet.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByGoogleId(String googleId);

    // Used to keep at least one active administrator
    long countByRoleAndEnabledTrue(Role role);

    // The administrator's user table: by a part of the email, the nickname or the full name (already lower case)
    @Query("""
            select u from User u
            where locate(:needle, lower(u.email)) > 0
               or locate(:needle, lower(u.nickname)) > 0
               or locate(:needle, lower(coalesce(u.fullName, ''))) > 0
            order by u.id
            """)
    List<User> search(@Param("needle") String needle);

    List<User> findAllByOrderByIdAsc();

    List<User> findAllByRoleOrderByIdAsc(Role role);

    // Locks every row of the given role, always in the same order: administrators who change roles at the same
    // moment wait for each other, so two of them cannot remove the last two administrators together
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.role = :role order by u.id")
    List<User> lockAllByRole(@Param("role") Role role);

    // SELECT ... FOR UPDATE: serializes concurrent changes of one account (e.g. two admins demoting each other)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);
}
