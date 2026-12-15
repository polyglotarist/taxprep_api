package com.taxprep.api.controller;

import com.taxprep.api.dto.request.CloseEstimateRequest;
import com.taxprep.api.dto.request.QuoteEstimateRequest;
import com.taxprep.api.dto.response.EstimateResponse;
import com.taxprep.api.service.EstimateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/estimates")
@RequiredArgsConstructor
@Tag(name = "Estimates", description = "Clients asking for a price, and the firm's answers")
@PreAuthorize("hasAnyRole('ADMIN','FRONT_DESK')")
public class EstimateController {

    private final EstimateService estimates;

    @GetMapping
    @Operation(summary = "Open requests, oldest first")
    public List<EstimateResponse> open() {
        return estimates.open();
    }

    @PostMapping("/{id}/quote")
    @Operation(summary = "Send the client a price (again, if it changed or expired)")
    public EstimateResponse quote(@PathVariable Long id, @Valid @RequestBody QuoteEstimateRequest request,
                                  @Parameter(hidden = true) Authentication auth) {
        return estimates.quote(id, request, auth.getName());
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "Tell the client the firm can't take this work")
    public EstimateResponse close(@PathVariable Long id, @Valid @RequestBody CloseEstimateRequest request,
                                  @Parameter(hidden = true) Authentication auth) {
        return estimates.close(id, request.reason(), auth.getName());
    }
}
