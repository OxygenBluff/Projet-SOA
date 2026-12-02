package com.example.lab_data.controller;

import com.example.lab_data.dto.ExperimentExport;
import com.example.lab_data.service.ExportService;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/experiments/{experimentId}/export")
public class ExportController {

    private final ExportService service;

    public ExportController(ExportService service) {
        this.service = service;
    }

    @GetMapping
    public ExperimentExport export(@PathVariable UUID experimentId) {
        return service.export(experimentId);
    }
}