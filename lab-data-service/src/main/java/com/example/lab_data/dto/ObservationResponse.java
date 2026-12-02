package com.example.lab_data.dto;
import com.example.lab_data.model.Observation;
import java.time.Instant;
import java.util.UUID;

public record ObservationResponse(
        UUID id,
        UUID experimentId,
        String text,
        String author,
        Instant createdAt) {

    public static ObservationResponse from(Observation o) {
        return new ObservationResponse(o.getId(), o.getExperimentId(), o.getText(),
                o.getAuthor(), o.getCreatedAt());
    }
}

