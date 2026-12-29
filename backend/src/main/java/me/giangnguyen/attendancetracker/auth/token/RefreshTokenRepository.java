package me.giangnguyen.attendancetracker.auth.token;

import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.Optional;
import me.giangnguyen.attendancetracker.user.User;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
    @Query("""
            select u from RefreshToken t join t.user u
            where t.refreshToken = :hash and t.isRevoked = false
              and t.expiresAt > :now and u.isActive = true
            """)
    Optional<User> findActiveOwner(@Param("hash") String hash, @Param("now") OffsetDateTime now);

    @Modifying
    @Query("update RefreshToken t set t.isRevoked = true where t.refreshToken = :hash")
    void revoke(@Param("hash") String hash);

    @Modifying
    @Query("update RefreshToken t set t.isRevoked = true where t.user.id = :userId")
    void revokeByUserId(@Param("userId") UUID userId);

    boolean existsByUserIdAndRefreshTokenAndIsRevokedFalseAndExpiresAtAfter(
            @Param("userId") UUID userId, @Param("tokenHash") String tokenHash, @Param("now") OffsetDateTime now);

    // Rotate atomically so concurrent logins leave only one token per user.
    @Modifying
    @NativeQuery("""
            INSERT INTO refresh_tokens (user_id, refresh_token, expires_at)
            VALUES (:userId, :tokenHash, :expiresAt)
            ON CONFLICT (user_id) DO UPDATE
            SET refresh_token = excluded.refresh_token, is_revoked = false,
                expires_at = excluded.expires_at, created_at = excluded.created_at
            """)
    void replace(@Param("userId") UUID userId, @Param("tokenHash") String tokenHash,
                 @Param("expiresAt") OffsetDateTime expiresAt);
}
