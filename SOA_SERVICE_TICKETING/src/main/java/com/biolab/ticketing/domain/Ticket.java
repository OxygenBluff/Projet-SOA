package com.biolab.ticketing.domain;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.biolab.ticketing.ws.Permission;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;


@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "tickets", indexes = @Index(name = "idx_tickets_session", columnList = "sessionId"))
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String userId;       // JWT "sub"

    @Column(nullable = false)
    private String sessionId;    // JWT "sid"

    @Column(nullable = false)
    private String resourceId;   // experiment id

    //the permissions -> can do an entity table ORR
    //@ElementCollection -> tells JPA to just load this list of PLAIN values in a seperate table
    // @CollectionTable -> where to STORE said collcetion, Table name + WHICH COLUMN POINTS BACK TO THE TICKET ITSELF !!

    //WHY THO ? -> the permissions HAVE ABSOLUTELY NO DATA of their own ! just values of the ticket nothing else

    //fetch type ? -> EAGER !! small collection + crucial for each ticket

    //@Enumerated -> so in the DB it's saved as STRINGS not numbers..
    //HOWEVER ! the actual permissions enum ? -> GENERATED AT COMPILE TIME  from the XSD -> in the contract! contract first after all
    // <xs:simpleType> with an <xs:enumeration>

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "ticket_permissions", joinColumns = @JoinColumn(name = "ticket_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "permission", nullable = false)
    private Set<Permission> permissions = new HashSet<>();

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private boolean revoked;


    //Revoked field is ALWAYS initially false so..
    public Ticket(String userId, String sessionId, String resourceId,
                  Set<Permission> permissions, Instant createdAt, Instant expiresAt) {
        this.userId = userId;
        this.sessionId = sessionId;
        this.resourceId = resourceId;
        this.permissions = new HashSet<>(permissions);
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.revoked = false;
    }

}
