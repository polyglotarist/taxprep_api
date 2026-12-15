package com.taxprep.api.api;

import com.taxprep.api.config.JwtConfig;
import com.taxprep.api.config.SecurityConfig;
import com.taxprep.api.controller.EngagementController;
import com.taxprep.api.dto.response.EngagementResponse;
import com.taxprep.api.dto.response.StatusChangeResponse;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.service.EngagementService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EngagementController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(username = "preparer@taxprep.test", roles = "PREPARER")
class EngagementControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean EngagementService engagementService;

    static EngagementResponse engagement(EngagementStatus status) {
        return new EngagementResponse(10L, 1L, "Maria Lopez", 1L, "1040", "Individual Return (Form 1040)",
            (short) 2025, 2L, "preparer@taxprep.test", "Sam Rivera", status, status.next(), false, LocalDate.of(2026, 4, 15),
            new BigDecimal("275.00"), null, null, null, Instant.parse("2026-02-10T15:00:00Z"),
            LocalDate.of(2026, 4, 15), null, null, null, null, null, true, null, null);
    }

    @Test
    void create_returns201AndPassesTheCaller() throws Exception {
        when(engagementService.create(any(), eq("preparer@taxprep.test"))).thenReturn(engagement(EngagementStatus.DRAFT));

        mockMvc.perform(post("/api/v1/engagements").contentType(MediaType.APPLICATION_JSON).content("""
                {"clientId":1,"serviceId":1,"taxYear":2025}
                """))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/api/v1/engagements/10"))
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andExpect(jsonPath("$.dueDate").value("2026-04-15"))
            .andExpect(jsonPath("$.allowedNextStatuses.length()").value(2));
    }

    @Test
    void create_withMissingFieldsAndOldYear_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/engagements").contentType(MediaType.APPLICATION_JSON).content("""
                {"taxYear":1999}
                """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.clientId").exists())
            .andExpect(jsonPath("$.fieldErrors.serviceId").exists())
            .andExpect(jsonPath("$.fieldErrors.taxYear").exists());
    }

    @Test
    @WithMockUser(roles = "REVIEWER")
    void create_asReviewer_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/engagements").contentType(MediaType.APPLICATION_JSON).content("""
                {"clientId":1,"serviceId":1,"taxYear":2025}
                """))
            .andExpect(status().isForbidden());
    }

    @Test
    void create_whenDuplicate_returns409() throws Exception {
        when(engagementService.create(any(), any())).thenThrow(new BusinessRuleException("duplicate"));

        mockMvc.perform(post("/api/v1/engagements").contentType(MediaType.APPLICATION_JSON).content("""
                {"clientId":1,"serviceId":1,"taxYear":2025}
                """))
            .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "REVIEWER")
    void search_withFilters_returnsPage() throws Exception {
        when(engagementService.search(eq(EngagementStatus.IN_REVIEW), eq(null), eq(2L), eq((short) 2025), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(engagement(EngagementStatus.IN_REVIEW))));

        mockMvc.perform(get("/api/v1/engagements")
                .param("status", "IN_REVIEW").param("preparerId", "2").param("taxYear", "2025"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].clientName").value("Maria Lopez"));
    }

    @Test
    void getById_returns200() throws Exception {
        when(engagementService.getById(10L)).thenReturn(engagement(EngagementStatus.DRAFT));

        mockMvc.perform(get("/api/v1/engagements/10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.serviceCode").value("1040"));
    }

    @Test
    void changeStatus_returns200() throws Exception {
        when(engagementService.changeStatus(10L, EngagementStatus.LETTER_SENT, "Emailed", "preparer@taxprep.test"))
            .thenReturn(engagement(EngagementStatus.LETTER_SENT));

        mockMvc.perform(patch("/api/v1/engagements/10/status").contentType(MediaType.APPLICATION_JSON).content("""
                {"status":"LETTER_SENT","note":"Emailed"}
                """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("LETTER_SENT"));
    }

    @Test
    void changeStatus_withUnknownStatus_returns400() throws Exception {
        mockMvc.perform(patch("/api/v1/engagements/10/status").contentType(MediaType.APPLICATION_JSON).content("""
                {"status":"DONE"}
                """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void changeStatus_illegalMove_returns409() throws Exception {
        when(engagementService.changeStatus(eq(10L), eq(EngagementStatus.FILED), any(), any()))
            .thenThrow(new BusinessRuleException("cannot move"));

        mockMvc.perform(patch("/api/v1/engagements/10/status").contentType(MediaType.APPLICATION_JSON).content("""
                {"status":"FILED"}
                """))
            .andExpect(status().isConflict());
    }

    @Test
    void assignPreparer_asPreparer_returns403() throws Exception {
        mockMvc.perform(patch("/api/v1/engagements/10/preparer").contentType(MediaType.APPLICATION_JSON).content("""
                {"preparerId":2}
                """))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "FRONT_DESK")
    void assignPreparer_asFrontDesk_returns200() throws Exception {
        when(engagementService.assignPreparer(10L, 2L)).thenReturn(engagement(EngagementStatus.SIGNED));

        mockMvc.perform(patch("/api/v1/engagements/10/preparer").contentType(MediaType.APPLICATION_JSON).content("""
                {"preparerId":2}
                """))
            .andExpect(status().isOk());
        verify(engagementService).assignPreparer(10L, 2L);
    }

    @Test
    void setExtension_returns200() throws Exception {
        when(engagementService.setExtension(10L, true)).thenReturn(engagement(EngagementStatus.IN_PREP));

        mockMvc.perform(patch("/api/v1/engagements/10/extension").contentType(MediaType.APPLICATION_JSON).content("""
                {"extensionFiled":true}
                """))
            .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void history_asClient_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/engagements/10/history"))
            .andExpect(status().isForbidden());
    }

    @Test
    void history_returnsChanges() throws Exception {
        when(engagementService.history(10L)).thenReturn(List.of(
            new StatusChangeResponse(null, EngagementStatus.DRAFT, "front_desk@taxprep.test", "Engagement opened",
                Instant.parse("2026-02-10T15:00:00Z"))));

        mockMvc.perform(get("/api/v1/engagements/10/history"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].toStatus").value("DRAFT"));
    }
}
