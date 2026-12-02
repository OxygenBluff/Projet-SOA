package com.example.lab_data.service;

import com.example.lab_data.dto.ResultRequest;
import com.example.lab_data.model.ExperimentResult;
import com.example.lab_data.repository.ExperimentResultRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ResultService {

    private final ExperimentResultRepository repository;
    private final ExperimentService experiments;

    public ResultService(ExperimentResultRepository repository, ExperimentService experiments) {
        this.repository = repository;
        this.experiments = experiments;
    }

    public List<ExperimentResult> list(UUID experimentId) {
        experiments.getById(experimentId);   // throws NotFoundException (404) if it doesn't exist
        return repository.findByExperimentIdOrderByRecordedAtAsc(experimentId);
    }

    public ExperimentResult add(UUID experimentId, ResultRequest request, String userId) {
        experiments.getById(experimentId);
        ExperimentResult r = new ExperimentResult();
        r.setExperimentId(experimentId);
        r.setLabel(request.label());
        r.setValue(request.value());
        r.setUnit(request.unit());
        r.setRecordedAt(request.recordedAt() != null ? request.recordedAt() : Instant.now());
        r.setRecordedBy(userId);
        return repository.save(r);
    }
}