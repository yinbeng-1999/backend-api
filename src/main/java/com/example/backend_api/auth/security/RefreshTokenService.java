package com.example.backend_api.auth.security;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenService {

    public static final long TOKEN_LIFETIME_SECONDS = 30L * 24 * 60 * 60;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final JdbcTemplate jdbcTemplate;

    public RefreshTokenService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public IssuedRefreshToken issue(Long userId) {
        String rawToken = newRandomToken();
        Instant expiresAt = Instant.now().plusSeconds(TOKEN_LIFETIME_SECONDS);

        jdbcTemplate.update(
            "INSERT INTO refresh_tokens (token_hash, family_id, user_id, expires_at) " +
                "VALUES (?, ?, ?, ?)",
            hashToken(rawToken),
            UUID.randomUUID(),
            userId,
            Timestamp.from(expiresAt)
        );

        return new IssuedRefreshToken(rawToken, expiresAt);
    }

    @Transactional
    public RotationResult rotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return RotationResult.invalid();
        }

        String oldHash = hashToken(rawToken);
        List<StoredRefreshToken> matches = jdbcTemplate.query(
            "SELECT rt.family_id, rt.user_id, rt.expires_at, rt.revoked_at, u.email " +
                "FROM refresh_tokens rt " +
                "JOIN users u ON u.id = rt.user_id " +
                "WHERE rt.token_hash = ? FOR UPDATE OF rt",
            (resultSet, rowNum) -> new StoredRefreshToken(
                resultSet.getObject("family_id", UUID.class),
                resultSet.getLong("user_id"),
                resultSet.getTimestamp("expires_at").toInstant(),
                resultSet.getTimestamp("revoked_at") == null
                    ? null
                    : resultSet.getTimestamp("revoked_at").toInstant(),
                resultSet.getString("email")
            ),
            oldHash
        );

        if (matches.isEmpty()) {
            return RotationResult.invalid();
        }

        StoredRefreshToken storedToken = matches.getFirst();
        if (storedToken.revokedAt() != null) {
            revokeFamily(storedToken.familyId());
            return RotationResult.invalid();
        }
        if (!storedToken.expiresAt().isAfter(Instant.now())) {
            return RotationResult.invalid();
        }

        jdbcTemplate.update(
            "UPDATE refresh_tokens SET revoked_at = CURRENT_TIMESTAMP WHERE token_hash = ?",
            oldHash
        );

        String newToken = newRandomToken();
        Instant newExpiresAt = Instant.now().plusSeconds(TOKEN_LIFETIME_SECONDS);
        jdbcTemplate.update(
            "INSERT INTO refresh_tokens (token_hash, family_id, user_id, expires_at) " +
                "VALUES (?, ?, ?, ?)",
            hashToken(newToken),
            storedToken.familyId(),
            storedToken.userId(),
            Timestamp.from(newExpiresAt)
        );

        return RotationResult.valid(
            storedToken.userId(),
            storedToken.email(),
            newToken,
            newExpiresAt
        );
    }

    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }

        List<UUID> families = jdbcTemplate.query(
            "SELECT family_id FROM refresh_tokens WHERE token_hash = ?",
            (resultSet, rowNum) -> resultSet.getObject("family_id", UUID.class),
            hashToken(rawToken)
        );
        if (!families.isEmpty()) {
            revokeFamily(families.getFirst());
        }
    }

    private void revokeFamily(UUID familyId) {
        jdbcTemplate.update(
            "UPDATE refresh_tokens SET revoked_at = CURRENT_TIMESTAMP " +
                "WHERE family_id = ? AND revoked_at IS NULL",
            familyId
        );
    }

    private String newRandomToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    public record IssuedRefreshToken(String token, Instant expiresAt) {}

    public record RotationResult(
        boolean valid,
        Long userId,
        String email,
        String token,
        Instant expiresAt
    ) {
        static RotationResult invalid() {
            return new RotationResult(false, null, null, null, null);
        }

        static RotationResult valid(Long userId, String email, String token, Instant expiresAt) {
            return new RotationResult(true, userId, email, token, expiresAt);
        }
    }

    private record StoredRefreshToken(
        UUID familyId,
        Long userId,
        Instant expiresAt,
        Instant revokedAt,
        String email
    ) {}
}
