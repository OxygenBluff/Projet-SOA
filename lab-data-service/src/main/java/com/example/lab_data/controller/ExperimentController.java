package com.example.lab_data.controller;

import com.example.lab_data.dto.ExperimentRequest;
import com.example.lab_data.dto.ExperimentResponse;
import com.example.lab_data.dto.ExperimentSummary;
import com.example.lab_data.exception.ForbiddenException;
import com.example.lab_data.service.ExperimentService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/experiments")
public class ExperimentController {

    private final ExperimentService service;

    public ExperimentController(ExperimentService service) {
        this.service = service;
    }

    @GetMapping
    public List<ExperimentSummary> list() {
        return service.list().stream().map(ExperimentSummary::from).toList();
    }

    @GetMapping("/{id}")
    public ExperimentResponse get(@PathVariable UUID id) {
        return ExperimentResponse.from(service.getById(id));
    }


    private static final int MIN_CLEARANCE_TO_CREATE = 2;   // proposal, to confirm with the team

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExperimentResponse create(@Valid @RequestBody ExperimentRequest request,
                                     @AuthenticationPrincipal Jwt jwt) {
        Object claim = jwt.getClaim("clearance");
        int clearance = claim instanceof Number n ? n.intValue() : 0;
        if (clearance < MIN_CLEARANCE_TO_CREATE) {
            throw new ForbiddenException("Not allowed to create experiments");
        }
        return ExperimentResponse.from(service.create(request, jwt.getSubject()));
    }
}