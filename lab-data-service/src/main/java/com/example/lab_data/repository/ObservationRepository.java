package com.example.lab_data.repository;

import com.example.lab_data.model.Observation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ObservationRepository extends JpaRepository<Observation, UUID> {
    Page<Observation> findByExperimentId(UUID experimentId, Pageable pageable);
    List<Observation> findByExperimentIdOrderByCreatedAtAsc(UUID experimentId);
    void deleteByExperimentId(UUID experimentId);
}
