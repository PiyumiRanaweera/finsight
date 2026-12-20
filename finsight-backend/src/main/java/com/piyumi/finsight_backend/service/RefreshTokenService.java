package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.entity.RefreshToken;
import com.piyumi.finsight_backend.entity.User;
import com.piyumi.finsight_backend.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${app.jwt.refresh-expiration-ms}")
    private long refreshExpirationMs;

    public record Rotated(User user, String token) {}

    /** Returns the raw token for the client. Only its hash is stored. */
    @Transactional
    public String create(User user) {
        refreshTokenRepository.deleteExpiredForUser(user.getId(), Instant.now());

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        refreshTokenRepository.save(RefreshToken.builder()
                .tokenHash(hash(token))
                .expiresAt(Instant.now().plusMillis(refreshExpirationMs))
                .user(user)
                .build());
        return token;
    }

    // Rotation: validate -> delete old -> issue new
    @Transactional
    public Rotated validateAndRotate(String tokenValue) {
        if (tokenValue == null) throw invalid();
        String hash = hash(tokenValue);
        RefreshToken token = refreshTokenRepository.findByTokenHash(hash).orElseThrow(this::invalid);

        // Each token works once: if two requests race, only one deletes the row
        if (token.getExpiresAt().isBefore(Instant.now())
                || refreshTokenRepository.deleteByHash(hash) == 0) {
            throw invalid();
        }
        return new Rotated(token.getUser(), create(token.getUser()));
    }

    @Transactional
    public void revoke(String tokenValue) {
        if (tokenValue != null) refreshTokenRepository.deleteByHash(hash(tokenValue));
    }

    @Transactional
    public void revokeAll(User user) {
        refreshTokenRepository.deleteAllForUser(user.getId());
    }

    private ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token");
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // every JVM ships SHA-256
        }
    }
}
