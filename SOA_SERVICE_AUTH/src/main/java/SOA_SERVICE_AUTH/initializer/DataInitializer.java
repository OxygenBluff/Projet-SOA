package SOA_SERVICE_AUTH.initializer;


import SOA_SERVICE_AUTH.model.Role;
import SOA_SERVICE_AUTH.model.User;
import SOA_SERVICE_AUTH.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import static org.hibernate.engine.internal.Versioning.seed;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {
    //TESTING ACCOUNTS -> Passwords better be from the .env tho

    private static final String DEMO_PASSWORD = "password123";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        seed("student@biolab.test", Role.STUDENT, 1);       // 1= READ
        seed("researcher@biolab.test", Role.RESEARCHER, 2); // 2= READ + write
        seed("head@biolab.test", Role.RESEARCHER, 3);         // all thrree
    }

    private void seed(String email, Role role, int clearance) {
        if (userRepository.findByEmail(email).isPresent()) {
            return;
        }
        userRepository.save(User.builder()
                .email(email)
                .password(passwordEncoder.encode(DEMO_PASSWORD)) // stored as a BCrypt hash
                .role(role)
                .clearance(clearance)
                .build());
    }



}
