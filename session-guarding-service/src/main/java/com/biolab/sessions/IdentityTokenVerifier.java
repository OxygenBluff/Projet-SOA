package com.biolab.sessions;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

@Component
public class IdentityTokenVerifier {
    record Identity(UUID sid, String userId) {}
    private final JwtParser parser;

    public IdentityTokenVerifier(@Value("${sessions.public-key}") Resource keyResource) {
        try (InputStream input = keyResource.getInputStream()) {
            String pem = new String(input.readAllBytes(), StandardCharsets.US_ASCII)
                    .replace("-----BEGIN PUBLIC KEY-----", "").replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");
            PublicKey key = KeyFactory.getInstance("RSA")
                    .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(pem)));
            parser = Jwts.parser().verifyWith(key).build();
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot load Auth's public verification key", ex);
        }
    }

    Optional<Identity> verifyBearer(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return Optional.empty();
        }
        try {
            var signed = parser.parseSignedClaims(authorization.substring(7).trim());
            if (!Jwts.SIG.RS256.getId().equals(signed.getHeader().getAlgorithm())) {
                return Optional.empty();
            }
            Claims claims = signed.getPayload();
            String subject = claims.getSubject();
            String sid = claims.get("sid", String.class);
            if (claims.getExpiration() == null || "refresh".equals(claims.get("type"))
                    || subject == null || subject.isBlank() || sid == null) {
                return Optional.empty();
            }
            UUID sessionId = UUID.fromString(sid);
            return sessionId.toString().equalsIgnoreCase(sid)
                    ? Optional.of(new Identity(sessionId, subject)) : Optional.empty();
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
