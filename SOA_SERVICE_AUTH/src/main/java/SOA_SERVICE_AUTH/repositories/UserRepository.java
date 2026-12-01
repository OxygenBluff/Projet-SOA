package SOA_SERVICE_AUTH.repositories;

import SOA_SERVICE_AUTH.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> { //UUID type wow
    Optional<User> findByEmail(String email);
}
