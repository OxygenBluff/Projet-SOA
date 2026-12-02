package com.example.lab_data.dto;
import com.example.lab_data.model.Experiment;
import com.example.lab_data.model.ExperimentStatus;
import java.time.Instant;
import java.util.UUID;
public record ExperimentResponse(UUID id, String title, String description, ExperimentStatus status, String createdBy, Instant createdAt) {
    public static ExperimentResponse from(Experiment e) {
        return new ExperimentResponse(e.getId(),e.getTitle(),e.getDescription(),e.getStatus(),e.getCreatedBy(),e.getCreatedAt());
    }
}
