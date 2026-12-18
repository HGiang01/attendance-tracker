package me.giangnguyen.attendancetracker.auth.token;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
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
