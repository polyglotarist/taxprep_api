package com.taxprep.api.service.impl;

import com.taxprep.api.dto.request.CreateTaxServiceRequest;
import com.taxprep.api.dto.request.UpdateTaxServiceRequest;
import com.taxprep.api.dto.response.ServiceCategoryResponse;
import com.taxprep.api.dto.response.TaxServiceResponse;
import com.taxprep.api.entity.ServiceCategory;
import com.taxprep.api.entity.TaxService;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.mapper.ServiceCategoryMapper;
import com.taxprep.api.mapper.TaxServiceMapper;
import com.taxprep.api.repository.ServiceCategoryRepository;
import com.taxprep.api.repository.TaxServiceRepository;
import com.taxprep.api.service.TaxServiceCatalog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaxServiceCatalogImpl implements TaxServiceCatalog {

    private final TaxServiceRepository serviceRepository;
    private final ServiceCategoryRepository categoryRepository;
    private final TaxServiceMapper serviceMapper;
    private final ServiceCategoryMapper categoryMapper;

    @Override
    @Transactional
    public TaxServiceResponse create(CreateTaxServiceRequest request) {
        String code = request.code().trim().toUpperCase();
        if (serviceRepository.existsByCode(code)) {
            throw new BusinessRuleException("Service " + code + " already exists");
        }
        ServiceCategory category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Service category", request.categoryId()));

        TaxService service = new TaxService();
        service.setCode(code);
        service.setName(request.name().trim());
        service.setBaseFee(request.baseFee());
        service.setEstimatedHours(request.estimatedHours());
        service.setDescription(request.description());
        service.setActive(true);
        service.setCategory(category);

        TaxService saved = serviceRepository.save(service);
        log.info("Service {} created", saved.getCode());
        return serviceMapper.toResponse(saved);
    }

    @Override
    public TaxServiceResponse getById(Long id) {
        return serviceMapper.toResponse(findService(id));
    }

    @Override
    public Page<TaxServiceResponse> getAll(Boolean active, Pageable pageable) {
        Page<TaxService> services = (active == null)
                ? serviceRepository.findAll(pageable)
                : serviceRepository.findByActive(active, pageable);
        return services.map(serviceMapper::toResponse);
    }

    @Override
    @Transactional
    public TaxServiceResponse update(Long id, UpdateTaxServiceRequest request) {
        TaxService service = findService(id);
        if (request.baseFee() != null) {
            log.info("Service {} fee {} -> {}", service.getCode(), service.getBaseFee(), request.baseFee());
            service.setBaseFee(request.baseFee());
        }
        if (request.estimatedHours() != null) {
            service.setEstimatedHours(request.estimatedHours());
        }
        if (request.active() != null && request.active() != service.isActive()) {
            log.info("Service {} {}", service.getCode(), request.active() ? "activated" : "deactivated");
            service.setActive(request.active());
        }
        return serviceMapper.toResponse(service);
    }

    @Override
    public List<ServiceCategoryResponse> getCategories() {
        return categoryRepository.findAll().stream().map(categoryMapper::toResponse).toList();
    }

    private TaxService findService(Long id) {
        return serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service", id));
    }
}
