package com.example.lab_data.controller;

import com.example.lab_data.dto.ObservationRequest;
import com.example.lab_data.dto.ObservationResponse;
import com.example.lab_data.service.ObservationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/experiments/{experimentId}/observations")
public class ObservationController {

    private final ObservationService service;

    public ObservationController(ObservationService service) {
        this.service = service;
    }

    @GetMapping
    public List<ObservationResponse> list(@PathVariable UUID experimentId) {
        return service.list(experimentId).stream().map(ObservationResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ObservationResponse add(@PathVariable UUID experimentId,
                                   @Valid @RequestBody ObservationRequest request,
                                   @AuthenticationPrincipal Jwt jwt) {
        return ObservationResponse.from(service.add(experimentId, request, jwt.getSubject()));
    }
}