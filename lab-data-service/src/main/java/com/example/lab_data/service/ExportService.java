package com.example.lab_data.service;

import com.example.lab_data.dto.*;
import com.example.lab_data.model.Experiment;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class ExportService {

    private final ExperimentService experiments;
    private final ResultService results;
    private final ObservationService observations;

    public ExportService(ExperimentService experiments, ResultService results,
                         ObservationService observations) {
        this.experiments = experiments;
        this.results = results;
        this.observations = observations;
    }

    public ExperimentExport export(UUID experimentId) {
        Experiment e = experiments.getById(experimentId);
        return new ExperimentExport(
                ExperimentResponse.from(e),
                results.list(experimentId).stream().map(ResultResponse::from).toList(),
                observations.list(experimentId).stream().map(ObservationResponse::from).toList(),
                Instant.now());
    }
}