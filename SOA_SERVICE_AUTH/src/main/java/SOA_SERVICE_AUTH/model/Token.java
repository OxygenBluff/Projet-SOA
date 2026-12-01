package SOA_SERVICE_AUTH.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name="tokens")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Token {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String jti; //NO LONGER THE TOKEN STRING , just he jti claim

    //session ID
    @Column(nullable = false)
    private String sid;

    private boolean revoked;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

}
