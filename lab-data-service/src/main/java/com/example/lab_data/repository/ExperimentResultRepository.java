package com.example.lab_data.repository;

import com.example.lab_data.model.ExperimentResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ExperimentResultRepository extends JpaRepository<ExperimentResult, UUID> {
    List<ExperimentResult> findByExperimentIdOrderByRecordedAtAsc(UUID experimentId);
}