package com.example.lab_data.repository;
import com.example.lab_data.model.Experiment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
public interface ExperimentRepository extends JpaRepository<Experiment, UUID> {
}