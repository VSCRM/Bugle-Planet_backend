package net.bugleplanet.backend.repository;

import jakarta.persistence.LockModeType;
import net.bugleplanet.backend.entity.LoginAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, String> {
    // Creates the row for a first failure; two parallel first failures cannot collide
    @Modifying
    @Query(value = "INSERT INTO login_attempts (email) VALUES (:email) ON CONFLICT (email) DO NOTHING", nativeQuery = true)
    void insertIfAbsent(@Param("email") String email);

    // SELECT ... FOR UPDATE: parallel guesses for one email are counted one after another
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from LoginAttempt a where a.email = :email")
    Optional<LoginAttempt> findByEmailForUpdate(@Param("email") String email);
}
