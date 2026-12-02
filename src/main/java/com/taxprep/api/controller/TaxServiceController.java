package com.taxprep.api.controller;

import com.taxprep.api.dto.request.CreateTaxServiceRequest;
import com.taxprep.api.dto.request.UpdateTaxServiceRequest;
import com.taxprep.api.dto.response.TaxServiceResponse;
import com.taxprep.api.service.TaxServiceCatalog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/services")
@RequiredArgsConstructor
@Tag(name = "Service catalog", description = "Services the firm sells and their fees")
public class TaxServiceController {

    private final TaxServiceCatalog catalog;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Add a service to the catalog")
    @ApiResponse(responseCode = "201", description = "Service created")
    @ApiResponse(responseCode = "409", description = "Service code already exists")
    public ResponseEntity<TaxServiceResponse> create(@Valid @RequestBody CreateTaxServiceRequest request) {
        TaxServiceResponse created = catalog.create(request);
        return ResponseEntity.created(URI.create("/api/v1/services/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a service by id")
    public TaxServiceResponse getById(@PathVariable Long id) {
        return catalog.getById(id);
    }

    @GetMapping
    @Operation(summary = "List services, optionally only active or inactive ones")
    public Page<TaxServiceResponse> getAll(@RequestParam(required = false) Boolean active,
                                           @ParameterObject Pageable pageable) {
        return catalog.getAll(active, pageable);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Change a service's fee, estimated hours or active flag")
    public TaxServiceResponse update(@PathVariable Long id,
                                     @Valid @RequestBody UpdateTaxServiceRequest request) {
        return catalog.update(id, request);
    }
}
