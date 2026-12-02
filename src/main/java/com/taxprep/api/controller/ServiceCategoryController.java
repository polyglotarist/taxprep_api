package com.taxprep.api.controller;

import com.taxprep.api.dto.response.ServiceCategoryResponse;
import com.taxprep.api.service.TaxServiceCatalog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/service-categories")
@RequiredArgsConstructor
@Tag(name = "Service catalog")
public class ServiceCategoryController {

    private final TaxServiceCatalog catalog;

    @GetMapping
    @Operation(summary = "List service categories")
    public List<ServiceCategoryResponse> getAll() {
        return catalog.getCategories();
    }
}
