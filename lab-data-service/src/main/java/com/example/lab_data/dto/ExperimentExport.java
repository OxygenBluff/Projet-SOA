package com.example.lab_data.dto;

import java.time.Instant;
import java.util.List;

public record ExperimentExport(
        ExperimentResponse experiment,
        List<ResultResponse> results,
        List<ObservationResponse> observations,
        Instant exportedAt) {
}