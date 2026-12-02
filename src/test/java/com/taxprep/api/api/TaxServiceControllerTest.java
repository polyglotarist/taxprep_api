package com.taxprep.api.api;

import com.taxprep.api.config.JwtConfig;
import com.taxprep.api.config.SecurityConfig;
import com.taxprep.api.controller.ServiceCategoryController;
import com.taxprep.api.controller.TaxServiceController;
import com.taxprep.api.dto.response.ServiceCategoryResponse;
import com.taxprep.api.dto.response.TaxServiceResponse;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.service.TaxServiceCatalog;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({TaxServiceController.class, ServiceCategoryController.class})
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(roles = "ADMIN")
class TaxServiceControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean TaxServiceCatalog catalog;

    static final TaxServiceResponse TRUST_RETURN = new TaxServiceResponse(12L, "1041", "Trust and Estate Return",
            new BigDecimal("850.00"), new BigDecimal("6.0"), null, true, "BUS", "Business");

    @Test
    void create_withValidBody_returns201WithLocation() throws Exception {
        when(catalog.create(any())).thenReturn(TRUST_RETURN);

        mockMvc.perform(post("/api/v1/services")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {"code":"1041","name":"Trust and Estate Return","baseFee":850.00,"estimatedHours":6.0,"categoryId":2}
                    """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/services/12"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void create_withInvalidFields_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/services")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {"code":"","name":"Trust","baseFee":-5,"estimatedHours":0,"categoryId":2}
                    """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.code").exists())
                .andExpect(jsonPath("$.fieldErrors.baseFee").exists())
                .andExpect(jsonPath("$.fieldErrors.estimatedHours").exists());
    }

    @Test
    void create_whenDuplicate_returns409() throws Exception {
        when(catalog.create(any())).thenThrow(new BusinessRuleException("Service 1040 already exists"));

        mockMvc.perform(post("/api/v1/services")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {"code":"1040","name":"Dup","baseFee":1,"estimatedHours":1,"categoryId":1}
                    """))
                .andExpect(status().isConflict());
    }

    @Test
    void getById_whenMissing_returns404() throws Exception {
        when(catalog.getById(99L)).thenThrow(new ResourceNotFoundException("Service", 99L));

        mockMvc.perform(get("/api/v1/services/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void update_withNegativeFee_returns400() throws Exception {
        mockMvc.perform(patch("/api/v1/services/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {"baseFee":-1}
                    """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getCategories_returns200() throws Exception {
        when(catalog.getCategories()).thenReturn(List.of(
                new ServiceCategoryResponse(1L, "IND", "Individual", null)));

        mockMvc.perform(get("/api/v1/service-categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("IND"));
    }

    @Test
    void getAll_withActiveFilter_returnsPage() throws Exception {
        when(catalog.getAll(eq(true), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(TRUST_RETURN)));

        mockMvc.perform(get("/api/v1/services").param("active", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].code").value("1041"));
    }

    @Test
    void getById_whenPresent_returns200() throws Exception {
        when(catalog.getById(12L)).thenReturn(TRUST_RETURN);

        mockMvc.perform(get("/api/v1/services/12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Trust and Estate Return"));
    }

    @Test
    void update_withValidBody_returns200() throws Exception {
        when(catalog.update(eq(12L), any())).thenReturn(TRUST_RETURN);

        mockMvc.perform(patch("/api/v1/services/12")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {"baseFee":850.00,"active":true}
                    """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.baseFee").value(850.00));
    }

    @Test
    @WithAnonymousUser
    void getAll_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/services"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "PREPARER")
    void create_asPreparer_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/services")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                    {"code":"1041","name":"Trust","baseFee":850,"estimatedHours":6,"categoryId":2}
                    """))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void getAll_asClient_returns200() throws Exception {
        when(catalog.getAll(any(), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(TRUST_RETURN)));

        mockMvc.perform(get("/api/v1/services"))
                .andExpect(status().isOk());
    }
}
