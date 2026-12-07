package SOA_SERVICE_AUTH.controllers;

import SOA_SERVICE_AUTH.Dtos.AuthenticationRequest;
import SOA_SERVICE_AUTH.Dtos.AuthenticationResponse;
import SOA_SERVICE_AUTH.Dtos.RegisterRequest;
import SOA_SERVICE_AUTH.services.AuthenticationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth") // the Angular proxy rewrites /api/auth/... to /auth/...
@RequiredArgsConstructor
public class authController {

    private final AuthenticationService authService;

    @PostMapping("/register")
    public ResponseEntity<Void> register(@RequestBody RegisterRequest request) {
        authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/login")
    public AuthenticationResponse login(@RequestBody AuthenticationRequest request) {
        return authService.authenticate(request);
    }

    // the REFRESH token travels in the Authorization header: "Bearer <refresh token>"
    @PostMapping("/refresh")
    public AuthenticationResponse refresh(
            @RequestHeader(value = "Authorization", required = false) String header) {
        return authService.refresh(bearer(header));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader(value = "Authorization", required = false) String header) {
        authService.logout(bearer(header));
        return ResponseEntity.noContent().build();
    }

    //empty string = invalid token
    private static String bearer(String header) {
        return header != null && header.startsWith("Bearer ") ? header.substring(7).trim() : "";
    }
}