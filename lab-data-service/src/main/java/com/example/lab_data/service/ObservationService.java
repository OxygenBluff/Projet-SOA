package com.example.lab_data.service;

import com.example.lab_data.dto.ObservationRequest;
import com.example.lab_data.model.Observation;
import com.example.lab_data.repository.ObservationRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class ObservationService {

    private final ObservationRepository repository;
    private final ExperimentService experiments;

    public ObservationService(ObservationRepository repository, ExperimentService experiments) {
        this.repository = repository;
        this.experiments = experiments;
    }

    public List<Observation> list(UUID experimentId) {
        experiments.getById(experimentId);   // 404 if the experiment doesn't exist
        return repository.findByExperimentIdOrderByCreatedAtAsc(experimentId);
    }

    public Observation add(UUID experimentId, ObservationRequest request, String userId) {
        experiments.getById(experimentId);
        Observation o = new Observation();
        o.setExperimentId(experimentId);
        o.setText(request.text());
        o.setAuthor(userId);
        return repository.save(o);
    }
}