package com.piyumi.finsight_backend.repository;

import com.piyumi.finsight_backend.entity.RefreshToken;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    @EntityGraph(attributePaths = "user")
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /** Returns how many rows went away, so only one of two racing callers wins. */
    @Modifying
    @Query("delete from RefreshToken t where t.tokenHash = :tokenHash")
    int deleteByHash(String tokenHash);

    @Modifying
    @Query("delete from RefreshToken t where t.user.id = :userId")
    void deleteAllForUser(Long userId);

    @Modifying
    @Query("delete from RefreshToken t where t.user.id = :userId and t.expiresAt < :now")
    void deleteExpiredForUser(Long userId, Instant now);
}
