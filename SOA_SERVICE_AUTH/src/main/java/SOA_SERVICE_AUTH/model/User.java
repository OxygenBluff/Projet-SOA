package SOA_SERVICE_AUTH.model;


import jakarta.persistence.*;
import lombok.*;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Entity
@Getter @Setter @AllArgsConstructor @NoArgsConstructor @Builder
@Table(name="users") // user is RESERVED in postgres so..
public class User implements UserDetails {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID) // omg
    private UUID id;

    @Column(unique=true,nullable = false)
    private  String email; //UNIQUE ofc
    private String password;
    private int clearance; // 1 2 OR 3 NO MORE THAN THAT

    //role = ENUM
    @Enumerated(EnumType.STRING)
    private Role role;


    //UserDetails => ABSTRACT methods to override: getAuthorities

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() { //ROLE_ + role
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getUsername(){
        return email;
    }




}
