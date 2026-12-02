package com.example.lab_data.model;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;
 @Entity
 @Table(name = "experiments")
public class Experiment {

     @Id
     @GeneratedValue(strategy = GenerationType.UUID)
     private UUID id;

     @Column(nullable = false, length = 200)
     private String title;

     @Column(length = 4000)
     private String description;

     @Enumerated(EnumType.STRING)
     @Column(nullable = false, length = 20)
     private ExperimentStatus status = ExperimentStatus.PLANNED;

     @Column(nullable = false, updatable = false, length = 100)
     private String createdBy;

     @Column(nullable = false, updatable = false)
     private Instant createdAt;

     @PrePersist
     void onCreate() {
         createdAt = Instant.now();
     }

     public UUID getId() {return id;}

     public String getTitle() {return title;}
     public void setTitle(String title) {this.title = title;}

     public String getDescription() {return description;}
     public void setDescription(String description) {this.description = description;}

     public ExperimentStatus getStatus() {return status;}
     public void setStatus(ExperimentStatus status) {this.status = status;}

     public String getCreatedBy() {return createdBy;}
     public void setCreatedBy(String createdBy) {this.createdBy = createdBy;}

     public Instant getCreatedAt() {return createdAt;}
 }