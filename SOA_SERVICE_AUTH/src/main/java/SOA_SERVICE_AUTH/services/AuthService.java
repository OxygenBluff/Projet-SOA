package SOA_SERVICE_AUTH.services;


import SOA_SERVICE_AUTH.repositories.TokenRepository;
import SOA_SERVICE_AUTH.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepo;
    private final TokenRepository tokenRepo;


    //Save Token helper
    public void saveToken(User user, String tokenString){
        var token = Token
    }

}
