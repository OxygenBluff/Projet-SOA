package com.example.lab_data.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record ResultRequest(
        @NotBlank @Size(max = 200) String label,
        @NotNull Double value,
        @Size(max = 50) String unit,
        Instant recordedAt) {
}