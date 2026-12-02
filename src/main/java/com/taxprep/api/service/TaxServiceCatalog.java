package com.taxprep.api.service;

import com.taxprep.api.dto.request.CreateTaxServiceRequest;
import com.taxprep.api.dto.request.UpdateTaxServiceRequest;
import com.taxprep.api.dto.response.ServiceCategoryResponse;
import com.taxprep.api.dto.response.TaxServiceResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface TaxServiceCatalog {
    TaxServiceResponse create(CreateTaxServiceRequest request);
    TaxServiceResponse getById(Long id);
    Page<TaxServiceResponse> getAll(Boolean active, Pageable pageable);
    TaxServiceResponse update(Long id, UpdateTaxServiceRequest request);
    List<ServiceCategoryResponse> getCategories();
}
