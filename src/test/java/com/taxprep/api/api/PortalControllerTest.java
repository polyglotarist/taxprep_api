package com.taxprep.api.api;

import com.taxprep.api.config.JwtConfig;
import com.taxprep.api.config.SecurityConfig;
import com.taxprep.api.controller.PortalController;
import com.taxprep.api.dto.response.portal.PortalEngagementResponse;
import com.taxprep.api.dto.response.portal.PortalProfileResponse;
import com.taxprep.api.enums.EngagementStatus;
import com.taxprep.api.exception.ResourceNotFoundException;
import com.taxprep.api.service.DocumentService;
import com.taxprep.api.service.PortalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PortalController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(username = "maria@example.com", roles = "CLIENT")
class PortalControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean PortalService portal;

    static PortalEngagementResponse engagement(EngagementStatus status) {
        return new PortalEngagementResponse(4L, "1040", "Individual Return", (short) 2026, status, null, false,
            new BigDecimal("275.00"), 3, 1, 2, 0, null, false, null);
    }

    @Test
    void me_usesTheSignedInLogin() throws Exception {
        when(portal.me("maria@example.com")).thenReturn(new PortalProfileResponse("Maria Lopez", "Maria", "Lopez",
            "maria@example.com", null, null, null, null, null, "***-**-4321"));

        mockMvc.perform(get("/api/v1/portal/me"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.maskedTaxId").value("***-**-4321"));
    }

    @Test
    void engagements_returnsList() throws Exception {
        when(portal.engagements("maria@example.com")).thenReturn(List.of(engagement(EngagementStatus.AWAITING_DOCS)));

        mockMvc.perform(get("/api/v1/portal/engagements"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].documentsRequired").value(3));
    }

    @Test
    void sign_withoutName_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/portal/engagements/4/sign").contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\" \"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void sign_returnsSigned() throws Exception {
        when(portal.signLetter("maria@example.com", 4L, "Maria Lopez")).thenReturn(engagement(EngagementStatus.SIGNED));

        mockMvc.perform(post("/api/v1/portal/engagements/4/sign").contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Maria Lopez\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SIGNED"));
    }

    @Test
    void someoneElsesDocuments_return404() throws Exception {
        when(portal.documents("maria@example.com", 99L)).thenThrow(new ResourceNotFoundException("Engagement", 99L));

        mockMvc.perform(get("/api/v1/portal/engagements/99/documents")).andExpect(status().isNotFound());
    }

    @Test
    void uploadAndDownload() throws Exception {
        when(portal.upload(eq("maria@example.com"), eq(19L), any())).thenReturn(null);
        mockMvc.perform(multipart("/api/v1/portal/documents/19/file")
                .file(new MockMultipartFile("file", "id.pdf", null, "%PDF-1.4".getBytes())))
            .andExpect(status().isOk());

        when(portal.download("maria@example.com", 19L)).thenReturn(new DocumentService.StoredFile(
            new ByteArrayResource("%PDF-1.4".getBytes()), "id.pdf", "application/pdf", 8));
        mockMvc.perform(get("/api/v1/portal/documents/19/file"))
            .andExpect(status().isOk())
            .andExpect(content().bytes("%PDF-1.4".getBytes()));
    }

    @Test
    void invoices_returnsList() throws Exception {
        when(portal.invoices("maria@example.com")).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/portal/invoices")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void staff_cannotUseThePortal() throws Exception {
        mockMvc.perform(get("/api/v1/portal/engagements")).andExpect(status().isForbidden());
    }
}
