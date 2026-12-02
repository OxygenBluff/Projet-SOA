package com.example.lab_data.dto;

import com.example.lab_data.model.Experiment;
import java.util.UUID;

public record ExperimentSummary(UUID id, String title) {

    public static ExperimentSummary from(Experiment e) {
        return new ExperimentSummary(e.getId(), e.getTitle());
    }
}