package me.giangnguyen.attendancetracker.auth.token;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.keygen.Base64StringKeyGenerator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

import lombok.RequiredArgsConstructor;
import me.giangnguyen.attendancetracker.auth.exception.InvalidCredentialsException;

@Service
@RequiredArgsConstructor
public class TokenService {
    public static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(30);
    private static final Duration TOKEN_LIFETIME = Duration.ofHours(1);

    private final JwtEncoder jwtEncoder;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenRepository refreshTokenRepository;
    private final Base64StringKeyGenerator generator =
            new Base64StringKeyGenerator(Base64.getUrlEncoder().withoutPadding(), 32);

    public String createRefreshCookie(String token) {
        return buildRefreshCookie(token, REFRESH_TOKEN_LIFETIME);
    }

    public String clearRefreshCookie() {
        return buildRefreshCookie("", Duration.ZERO);
    }

    private String buildRefreshCookie(String token, Duration lifetime) {
        return ResponseCookie.from("refresh_token", token)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path("/api/v1/auth")
                .maxAge(lifetime)
                .build().toString();
    }

    // Return the random token to the client and store only its hash.
    @Transactional
    public String issueRefreshTokenIfNeeded(UUID userId, String currentToken) {
        var now = OffsetDateTime.now();
        // Keep the original cookie expiration when the browser already has a valid token.
        if (currentToken != null && !currentToken.isBlank()
                && refreshTokenRepository.existsByUserIdAndRefreshTokenAndIsRevokedFalseAndExpiresAtAfter(
                        userId, hashRefreshToken(currentToken), now)) {
            return null;
        }


        String token = generator.generateKey();
        String hash = hashRefreshToken(token);
        var expiresAt = now.plus(REFRESH_TOKEN_LIFETIME);

        refreshTokenRepository.replace(userId, hash, expiresAt);
        return token;
    }

    @Transactional(readOnly = true)
    public String refreshAccessToken(String token) {
        if (token == null || token.isBlank()) {
            throw new InvalidCredentialsException();
        }

        var user = refreshTokenRepository.findActiveOwner(hashRefreshToken(token), OffsetDateTime.now())
                .orElseThrow(InvalidCredentialsException::new);
        return generateToken(user.getId(), user.getRole());
    }

    @Transactional
    public void revokeRefreshToken(String token) {
        if (token != null && !token.isBlank()) {
            refreshTokenRepository.revoke(hashRefreshToken(token));
        }
    }

    @Transactional
    public void revokeUserRefreshTokens(UUID userId) {
        refreshTokenRepository.revokeByUserId(userId);
    }

    // SHA-256 lets us look up an opaque token without a signing key.
    public String hashRefreshToken(String token) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] tokenBytes = token.getBytes(StandardCharsets.UTF_8);
            byte[] hash = sha256.digest(tokenBytes);

            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    // The JWT encoder signs access tokens with the HS256 key from SecurityConfig.
    public String generateToken(UUID userId, String role) {
        Assert.hasText(role, "Role is required");
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .subject(userId.toString())
                .claim("role", role)
                .issuedAt(now)
                .expiresAt(now.plus(TOKEN_LIFETIME))
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public String hashPassword(String password) {
        Assert.hasText(password, "Password is required");
        return passwordEncoder.encode(password);
    }

    public boolean matchesPassword(String password, String passwordHash) {
        return password != null && passwordHash != null && passwordEncoder.matches(password, passwordHash);
    }
}
