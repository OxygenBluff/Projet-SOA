package com.example.lab_data.model;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity
@Table(name = "experiment_results")
public class ExperimentResult {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "experiment_id",nullable = false)
    private UUID experimentId;

    @Column(nullable = false ,length = 200)
    private String label;

    @Column(name = "measure_value",nullable = false)
    private double value;

    @Column(length = 50)
    private String unit;

    @Column(nullable = false)
    private Instant recordedAt;

    @Column(nullable = false,updatable = false , length = 100)
    private String recordedBy;
    public UUID getId() { return id; }
    public UUID getExperimentId() { return experimentId; }
    public void setExperimentId(UUID experimentId) { this.experimentId = experimentId; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public double getValue() { return value; }
    public void setValue(double value) { this.value = value; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }
    public String getRecordedBy() { return recordedBy; }
    public void setRecordedBy(String recordedBy) { this.recordedBy = recordedBy; }
}
