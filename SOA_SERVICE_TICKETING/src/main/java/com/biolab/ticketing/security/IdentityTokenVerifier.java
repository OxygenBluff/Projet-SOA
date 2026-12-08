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


//Verifying the JWT token, the header.payload part is SIGNED in the JWT , the signature is the 3rd part
//Verification steps
//1-split the token part s
//2-hash the header.payload (SHA 256)
//use the PUBLIC key to oopen the signature -> get the the original hash
//compare the two hashes , if same the JWT is legit
@Component
public class IdentityTokenVerifier {

    //what's needed from the token
    public record Identity(String userId, int clearance, String sessionId) { }

    private final PublicKey publicKey;

    public IdentityTokenVerifier(@Value("${ticketing.jwt.public-key-path}") String publicKeyPath) {
        this.publicKey = loadPublicKey(publicKeyPath);
    }

    // Empty (Optional) if the token is missing, forged, expired, a refresh token, or lacks a needed claim
    public Optional<Identity> verify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()//built in jwt aprser
                    .verifyWith(publicKey)//RSA -> verify with the PUBLIC key
                    .build()//the parser
                    //now the real functions : parse the claims = Split + check signature and expiry..
                    //-> throws a bunch of exceptiosn
                    .parseSignedClaims(token.trim())
                    .getPayload(); // the CLAIMS: getSubject, getClearance..

            // refresh token  = NOT A PROOF
            //WHY -> refresh token lasts.. 7 days.. a proof of indetity for 7 days is crazy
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
