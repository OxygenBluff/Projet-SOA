package SOA_SERVICE_AUTH.services;


import SOA_SERVICE_AUTH.Dtos.AuthenticationRequest;
import SOA_SERVICE_AUTH.Dtos.AuthenticationResponse;
import SOA_SERVICE_AUTH.Dtos.RegisterRequest;
import SOA_SERVICE_AUTH.exception.InvalidRefreshTokenException;
import SOA_SERVICE_AUTH.exception.UserAlreadyExistsException;
import SOA_SERVICE_AUTH.model.Role;
import SOA_SERVICE_AUTH.model.Token;
import SOA_SERVICE_AUTH.model.User;
import SOA_SERVICE_AUTH.repositories.TokenRepository;
import SOA_SERVICE_AUTH.repositories.UserRepository;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthenticationService {
    private final UserRepository userRepo;
    private final TokenRepository tokenRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;


    //Issue a new token
    private AuthenticationResponse issueTokens(User user, String sid) {
        String accessToken = jwtService.generateToken(user, sid);
        String refreshToken = jwtService.generateRefreshToken(user, sid);

        // store only the refresh token's jti (never the token itself)
        tokenRepo.save(Token.builder()
                .jti(jwtService.extractTokenId(refreshToken))
                .sid(sid)
                .revoked(false)
                .user(user)
                .build());

        return AuthenticationResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .build();
    }

    //1-Register method
    public void register(RegisterRequest request) {
        //already exists ?
        if (userRepo.findByEmail(request.getEmail()).isPresent()) {
            throw new UserAlreadyExistsException("The Email: " + request.getEmail() + " already exists.");
        }

        User user = User.builder()
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(Role.STUDENT)   // use YOUR lowest role constant here
                .clearance(1)
                .build();
        userRepo.save(user);
    }

    //2-Login method
    public AuthenticationResponse authenticate(AuthenticationRequest request) {
        // checks
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));

        User user = userRepo.findByEmail(request.getEmail())
                .orElseThrow(() -> new RuntimeException("User not found"));

        // ONE new session id per login (a second device = a second sid)
        String sid = UUID.randomUUID().toString();
        return issueTokens(user, sid);
    }

    //3-Refresh token
    public AuthenticationResponse refresh(String refreshToken) {
        try {
            if (!jwtService.isRefreshToken(refreshToken)) {
                throw new InvalidRefreshTokenException("Not a refresh token.");
            }

            String jti = jwtService.extractTokenId(refreshToken);
            String sid = jwtService.extractSessionId(refreshToken);
            UUID userId = UUID.fromString(jwtService.extractUserId(refreshToken));

            Token stored = tokenRepo.findByJti(jti)
                    .orElseThrow(() -> new InvalidRefreshTokenException("Unknown refresh token."));

            if (stored.isRevoked()) {
                // an already-used token came back: someone replayed it -> kill the whole session
                tokenRepo.deleteBySid(sid);
                throw new InvalidRefreshTokenException("Refresh token reuse detected, please login again.");
            }

            User user = userRepo.findById(userId)
                    .orElseThrow(() -> new InvalidRefreshTokenException("User no longer exists."));

            // rotation: this refresh token works only once
            stored.setRevoked(true);
            tokenRepo.save(stored);

            // same sid: it is still the same session
            return issueTokens(user, sid);

        } catch (JwtException | IllegalArgumentException e) {
            // bad signature, tampered, expired, malformed subject...
            throw new InvalidRefreshTokenException("The refresh token is invalid/expired, please login again.");
        }
    }

    //4-Logout  -> delete SESSION -> token delete by session
    public void logout(String refreshToken) {
        try {
            tokenRepo.deleteBySid(jwtService.extractSessionId(refreshToken));
        } catch (JwtException | IllegalArgumentException e) {
            // already expired or invalid: nothing to revoke
        }
    }










}
