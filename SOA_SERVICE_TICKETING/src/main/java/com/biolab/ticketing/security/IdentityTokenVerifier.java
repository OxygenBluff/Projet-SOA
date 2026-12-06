package com.biolab.ticketing.security;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;

/**
 * Verifies the identity JWT issued by Auth, locally, with Auth's PUBLIC key.
 * Never calls Auth. Checks the signature and the expiry (the parser does both).
 */
@Component
public class IdentityTokenVerifier {

    /** What we need from the token. */
    public record Identity(String userId, int clearance, String sessionId) { }

    private final PublicKey publicKey;

    public IdentityTokenVerifier(@Value("${ticketing.jwt.public-key-path}") String publicKeyPath) {
        this.publicKey = loadPublicKey(publicKeyPath);
    }

    /** Empty if the token is missing, forged, expired, a refresh token, or lacks a needed claim. */
    public Optional<Identity> verify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(publicKey)
                    .build()
                    .parseSignedClaims(token.trim())
                    .getPayload();

            // a refresh token must never be accepted as proof of identity here
            if ("refresh".equals(claims.get("type", String.class))) {
                return Optional.empty();
            }

            String userId = claims.getSubject();
            Integer clearance = claims.get("clearance", Integer.class);
            String sid = claims.get("sid", String.class);
            if (userId == null || clearance == null || sid == null) {
                return Optional.empty();
            }
            return Optional.of(new Identity(userId, clearance, sid));

        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static PublicKey loadPublicKey(String path) {
        try {
            String pem = Files.readString(Path.of(path))
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");
            byte[] der = Base64.getDecoder().decode(pem);
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Cannot load Auth's public key from '" + path + "'. Check ticketing.jwt.public-key-path", e);
        }
    }
}
