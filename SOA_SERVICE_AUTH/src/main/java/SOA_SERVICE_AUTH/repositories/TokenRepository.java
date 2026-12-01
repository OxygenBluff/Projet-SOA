package SOA_SERVICE_AUTH.repositories;

import SOA_SERVICE_AUTH.model.Token;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface TokenRepository extends JpaRepository<Token,Long> {
    Optional<Token> findByJti (String jti);

    @Transactional
    @Modifying
    void deleteBySid(String sid); //PANICK -> KILLS THE SESSION ALL TOGETHER
}
