package com.taxprep.api.unit;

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
import com.taxprep.api.service.impl.TaxServiceCatalogImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaxServiceCatalogImplTest {

    @Mock TaxServiceRepository serviceRepository;
    @Mock ServiceCategoryRepository categoryRepository;
    @Spy TaxServiceMapper serviceMapper = Mappers.getMapper(TaxServiceMapper.class);
    @Spy ServiceCategoryMapper categoryMapper = Mappers.getMapper(ServiceCategoryMapper.class);
    @InjectMocks TaxServiceCatalogImpl catalog;

    private static ServiceCategory business() {
        ServiceCategory c = new ServiceCategory();
        c.setId(2L);
        c.setCode("BUS");
        c.setName("Business");
        return c;
    }

    private static TaxService form1040() {
        TaxService s = new TaxService();
        s.setCode("1040");
        s.setBaseFee(new BigDecimal("275.00"));
        s.setEstimatedHours(new BigDecimal("2.0"));
        s.setActive(true);
        return s;
    }

    private static CreateTaxServiceRequest request(String code, Long categoryId) {
        return new CreateTaxServiceRequest(code, " Trust Return ", new BigDecimal("850.00"),
                new BigDecimal("6.0"), null, categoryId);
    }

    @Test
    void create_whenCodeIsNew_savesActiveServiceWithNormalisedCode() {
        when(serviceRepository.existsByCode("1041-T")).thenReturn(false);
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(business()));
        when(serviceRepository.save(any(TaxService.class))).thenAnswer(inv -> inv.getArgument(0));

        TaxServiceResponse response = catalog.create(request(" 1041-t ", 2L));

        assertThat(response.code()).isEqualTo("1041-T");
        assertThat(response.name()).isEqualTo("Trust Return");
        assertThat(response.active()).isTrue();
        assertThat(response.categoryCode()).isEqualTo("BUS");
    }

    @Test
    void create_whenCodeExists_throwsBusinessRuleException() {
        when(serviceRepository.existsByCode("1040")).thenReturn(true);

        assertThatThrownBy(() -> catalog.create(request("1040", 1L)))
                .isInstanceOf(BusinessRuleException.class);
        verify(serviceRepository, never()).save(any());
    }

    @Test
    void create_whenCategoryMissing_throwsNotFound() {
        when(serviceRepository.existsByCode("1041")).thenReturn(false);
        when(categoryRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> catalog.create(request("1041", 9L)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void update_changesOnlyFieldsThatAreSent() {
        when(serviceRepository.findById(1L)).thenReturn(Optional.of(form1040()));

        TaxServiceResponse response = catalog.update(1L,
                new UpdateTaxServiceRequest(new BigDecimal("295.00"), null, false));

        assertThat(response.baseFee()).isEqualByComparingTo("295.00");
        assertThat(response.estimatedHours()).isEqualByComparingTo("2.0");
        assertThat(response.active()).isFalse();
    }

    @Test
    void update_withHoursOnly_keepsFeeAndActiveFlag() {
        when(serviceRepository.findById(1L)).thenReturn(Optional.of(form1040()));

        TaxServiceResponse response = catalog.update(1L,
                new UpdateTaxServiceRequest(null, new BigDecimal("2.5"), true));

        assertThat(response.estimatedHours()).isEqualByComparingTo("2.5");
        assertThat(response.baseFee()).isEqualByComparingTo("275.00");
        assertThat(response.active()).isTrue();
    }

    @Test
    void getAll_withActiveFlag_usesActiveQuery() {
        when(serviceRepository.findByActive(eq(true), any(Pageable.class))).thenReturn(Page.empty());

        catalog.getAll(true, PageRequest.of(0, 10));

        verify(serviceRepository).findByActive(eq(true), any(Pageable.class));
    }

    @Test
    void getAll_withoutFlag_returnsEverything() {
        when(serviceRepository.findAll(any(Pageable.class))).thenReturn(Page.empty());

        catalog.getAll(null, PageRequest.of(0, 10));

        verify(serviceRepository).findAll(any(Pageable.class));
    }

    @Test
    void getById_whenMissing_throwsNotFound() {
        when(serviceRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> catalog.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getById_whenPresent_mapsService() {
        when(serviceRepository.findById(1L)).thenReturn(Optional.of(form1040()));

        assertThat(catalog.getById(1L).code()).isEqualTo("1040");
    }

    @Test
    void getCategories_mapsAll() {
        when(categoryRepository.findAll()).thenReturn(List.of(business()));

        List<ServiceCategoryResponse> categories = catalog.getCategories();

        assertThat(categories).extracting(ServiceCategoryResponse::code).containsExactly("BUS");
    }
}
