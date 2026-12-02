package com.example.lab_data.dto;

import com.example.lab_data.model.ExperimentResult;
import java.time.Instant;
import java.util.UUID;

public record ResultResponse(
        UUID id,
        UUID experimentId,
        String label,
        double value,
        String unit,
        Instant recordedAt,
        String recordedBy) {

    public static ResultResponse from(ExperimentResult r) {
        return new ResultResponse(r.getId(), r.getExperimentId(), r.getLabel(),
                r.getValue(), r.getUnit(), r.getRecordedAt(), r.getRecordedBy());
    }
}