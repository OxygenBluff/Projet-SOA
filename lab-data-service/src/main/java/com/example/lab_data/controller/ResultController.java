package com.example.lab_data.controller;

import com.example.lab_data.dto.ResultRequest;
import com.example.lab_data.dto.ResultResponse;
import com.example.lab_data.service.ResultService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/experiments/{experimentId}/results")
public class ResultController {

    private final ResultService service;

    public ResultController(ResultService service) {
        this.service = service;
    }

    @GetMapping
    public List<ResultResponse> list(@PathVariable UUID experimentId) {
        return service.list(experimentId).stream().map(ResultResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResultResponse add(@PathVariable UUID experimentId,
                              @Valid @RequestBody ResultRequest request,
                              @AuthenticationPrincipal Jwt jwt) {
        return ResultResponse.from(service.add(experimentId, request, jwt.getSubject()));
    }
}