package SOA_SERVICE_AUTH.services;


import SOA_SERVICE_AUTH.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import java.util.function.Function;

@Service
public class JwtService {
    //private key
    @Value("${jwt.private-key-path}")
    private String privateKeyPath;

    //public key
    @Value("${jwt.public-key-path}")
    private String publicKeyPath;

    private PrivateKey privateKey; //Built in java ??
    private PublicKey publicKey;



    //Keys -> yml  -> read it BUT it has a lot of.. noise ---BEGIN-- stuff -> remove = replace with empty
    private byte[] readPem(String path, String type) throws Exception {
        String pem = Files.readString(Path.of(path));

        pem = pem
                .replaceAll("-----BEGIN.*?-----", "")
                .replaceAll("-----END.*?-----", "")
                .replaceAll("\\s", "");

        return Base64.getDecoder().decode(pem);
    }

    @PostConstruct
    void loadKeys(){
        try{
            KeyFactory kf=KeyFactory.getInstance("RSA");
            //the factory strikes again
            privateKey =kf.generatePrivate(
                    new PKCS8EncodedKeySpec(readPem(privateKeyPath,"PRIVATE_KEY"))
            );

            publicKey =kf.generatePublic(
                    new X509EncodedKeySpec(readPem(publicKeyPath,"PUBLIC_KEY"))
            );


        }catch(Exception e){
            throw new IllegalStateException("ERROR: Couldn't load JWT keys in the Jwt service.",e);
        }
    }



    //15 mins expiration -> Long type IN CASE of overflow
    private final long jwtExpiration = 15L*60*1000;

    //7 day refresh token expiration
    private final long refreshExpiration =1000L*60*60*24*7;

    private String buildToken(Map<String, Object> extraClaims, String userId, long expiration) {
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .claims(extraClaims)
                .subject(userId) //user ID not email this time -> others users refer to user by ID
                //Ex: Ticketing service takes a userId !! also Audit..
                .issuedAt(new Date(System.currentTimeMillis()))
                .expiration(new Date(System.currentTimeMillis()+expiration))
                //SIGNATURE -> PRIVATE KEY, Public key for VERIFICATION
                .signWith(privateKey,Jwts.SIG.RS256) // locking the CLAIMS
                .compact(); //into a string
    }

    //session id -> Created at LOGIN
    // !! NOT USING SPRING SECURITY USER -> it ONLY gives:
    //getUsername
    //getPassword
    //getAuthorities
    //NO GET ID NO GET CLEARANCE
    public String generateToken(User user, String sid){
        //for extra claims -> ROLE + clearance level + session id
        Map<String,Object> extraClaims = new HashMap<>();

        //1-ROLE
        List<String> roles = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        extraClaims.put("roles",roles);

        //2-CLEARANCE LEVEL (0,1,2)
        extraClaims.put("clearance",user.getClearance());

        //3-SESSION ID
        extraClaims.put("sid",sid);


        return buildToken(extraClaims, user.getId().toString(), jwtExpiration);
    }

    //REFRESH TOKEN:
    public String generateRefreshToken(User user,String sid) {
        //extra claims = sid, + TYPE ? of the token mhm
        Map<String, Object> extraClaims = new HashMap<>();
        extraClaims.put("sid", sid);
        extraClaims.put("type", "refresh");
        return buildToken(new HashMap<>(), user.getId().toString(), refreshExpiration);
    }



    //extracting
    //A SPECIFIC CLAIM
    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        //function <Claims,T> ? ->claims = input (MAP OF ALL DATA!)
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    //ALL CLAIMS hashmap
    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(publicKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    //1-UserId
    public String extractUserId(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    //2-Session id sid
    public String extractSessionId(String token){
        return extractClaim(token, claims -> claims.get("sid",String.class));
    }


    //VERIFICATIONS
    //1-Expired ?
    private boolean isTokenExpired(String token) {
        Date expiration =  extractClaim(token,Claims::getExpiration); // Claims::getExp -> POINTS to the getExpiration method
        return expiration.before(new Date()); //expiration claim! date lt current one!
    }

    //2-Valid ? = SIGNATURE IS GOOD !!!
    public boolean isTokenValid(String token, UserDetails userId) {
        return extractUserId(token).equals(userId) && !isTokenExpired(token);
    }

    //3-Refresh token type ?
    public boolean isRefreshToken(String token){
        return extractClaim(token, claims -> claims.get("type", String.class))
                .equals("refresh");
    }

    //4- the ID -> jti ?
    public String extractTokenId(String token) {
        return extractClaim(token, Claims::getId);
    }


}
