package com.taxprep.api.controller;

import com.taxprep.api.dto.response.TaxServiceResponse;
import com.taxprep.api.service.EstimateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** What a visitor sees before they have an account. Open to everyone (SecurityConfig). */
@RestController
@RequestMapping("/api/v1/public")
@RequiredArgsConstructor
@Tag(name = "Public site")
public class PublicController {

    private final EstimateService estimates;

    @GetMapping("/services")
    @Operation(summary = "Services and starting prices", security = {})
    public List<TaxServiceResponse> services() {
        return estimates.publicServices();
    }
}
