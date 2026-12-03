package com.taxprep.api.api;

import com.taxprep.api.config.JwtConfig;
import com.taxprep.api.config.SecurityConfig;
import com.taxprep.api.controller.ClientController;
import com.taxprep.api.dto.response.ClientResponse;
import com.taxprep.api.enums.ClientType;
import com.taxprep.api.enums.FilingStatus;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.service.ClientService;
import com.taxprep.api.service.PortalAccessService;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ClientController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(roles = "FRONT_DESK")
class ClientControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean ClientService clientService;
    @MockitoBean PortalAccessService portalAccess;

    static final String MARIA = """
        {"clientType":"INDIVIDUAL","firstName":"Maria","lastName":"Lopez","email":"maria@example.com","taxIdLast4":"4321"}
        """;

    static final ClientResponse MARIA_RESPONSE = new ClientResponse(1L, ClientType.INDIVIDUAL, "Maria Lopez",
            "Maria", "Lopez", null, "maria@example.com", null, null, null, null, null,
            FilingStatus.SINGLE, "***-**-4321", null, false, null);

    @Test
    void create_returns201WithLocationAndMaskedTaxId() throws Exception {
        when(clientService.create(any())).thenReturn(MARIA_RESPONSE);

        mockMvc.perform(post("/api/v1/clients").contentType(MediaType.APPLICATION_JSON).content(MARIA))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/clients/1"))
                .andExpect(jsonPath("$.maskedTaxId").value("***-**-4321"))
                .andExpect(jsonPath("$.taxIdLast4").doesNotExist());
    }

    @Test
    void create_withInvalidFields_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/clients").contentType(MediaType.APPLICATION_JSON).content("""
                {"clientType":"BUSINESS","firstName":"","lastName":"Patel","email":"not-an-email","taxIdLast4":"123-45-6789","state":"Florida"}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.firstName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.taxIdLast4").exists())
                .andExpect(jsonPath("$.fieldErrors.state").exists())
                .andExpect(jsonPath("$.fieldErrors.businessName").value("is required for business clients"));
    }

    @Test
    void create_whenEmailTaken_returns409() throws Exception {
        when(clientService.create(any())).thenThrow(new BusinessRuleException("A client with this email already exists"));

        mockMvc.perform(post("/api/v1/clients").contentType(MediaType.APPLICATION_JSON).content(MARIA))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "REVIEWER")
    void create_asReviewer_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/clients").contentType(MediaType.APPLICATION_JSON).content(MARIA))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "REVIEWER")
    void search_asReviewer_returnsPage() throws Exception {
        when(clientService.search(eq("lop"), eq(ClientType.INDIVIDUAL), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(MARIA_RESPONSE)));

        mockMvc.perform(get("/api/v1/clients").param("query", "lop").param("type", "INDIVIDUAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].displayName").value("Maria Lopez"));
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void getById_asClient_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/clients/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getById_returns200() throws Exception {
        when(clientService.getById(1L)).thenReturn(MARIA_RESPONSE);

        mockMvc.perform(get("/api/v1/clients/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("maria@example.com"));
    }

    @Test
    void update_returns200() throws Exception {
        when(clientService.update(eq(1L), any())).thenReturn(MARIA_RESPONSE);

        mockMvc.perform(put("/api/v1/clients/1").contentType(MediaType.APPLICATION_JSON).content(MARIA))
                .andExpect(status().isOk());
    }

    @Test
    void anonymise_asFrontDesk_returns403() throws Exception {
        mockMvc.perform(delete("/api/v1/clients/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void anonymise_asAdmin_returns204() throws Exception {
        mockMvc.perform(delete("/api/v1/clients/1"))
                .andExpect(status().isNoContent());
        verify(clientService).anonymise(1L);
    }

    @Test
    void grantPortalAccess_withWeakPassword_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/clients/1/portal-access").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"maria@example.com","password":"password"}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").value("must contain a letter and a digit"));
    }

    @Test
    void grantPortalAccess_returns200() throws Exception {
        when(portalAccess.grant(eq(1L), any())).thenReturn(MARIA_RESPONSE);

        mockMvc.perform(post("/api/v1/clients/1/portal-access").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"maria@example.com","password":"Welcome2026"}
                """))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "PREPARER")
    void revokePortalAccess_asPreparer_returns403() throws Exception {
        mockMvc.perform(delete("/api/v1/clients/1/portal-access")).andExpect(status().isForbidden());
    }

    @Test
    void revokePortalAccess_returns200() throws Exception {
        when(portalAccess.revoke(1L)).thenReturn(MARIA_RESPONSE);

        mockMvc.perform(delete("/api/v1/clients/1/portal-access")).andExpect(status().isOk());
    }
}
