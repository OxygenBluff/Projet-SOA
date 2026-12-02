package com.example.lab_data.dto;
import com.example.lab_data.model.ExperimentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ExperimentRequest(@NotBlank @Size(max = 200) String title,
                                @Size(max = 4000) String description,
                                ExperimentStatus status){

}
