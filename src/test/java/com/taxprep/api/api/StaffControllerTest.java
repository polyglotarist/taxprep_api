package com.taxprep.api.api;

import com.taxprep.api.config.JwtConfig;
import com.taxprep.api.config.SecurityConfig;
import com.taxprep.api.controller.StaffController;
import com.taxprep.api.dto.response.StaffResponse;
import com.taxprep.api.enums.Role;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.service.StaffService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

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

@WebMvcTest(StaffController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(username = "admin@taxprep.test", roles = "ADMIN")
class StaffControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean StaffService staffService;

    static final StaffResponse SAM = new StaffResponse(2L, "preparer@taxprep.test", "Sam Rivera", Role.PREPARER, true, 25, 3, 1);

    @Test
    @WithMockUser(roles = "FRONT_DESK")
    void list_withWorkload() throws Exception {
        when(staffService.list(Role.PREPARER)).thenReturn(List.of(SAM));

        mockMvc.perform(get("/api/v1/staff").param("role", "PREPARER"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].fullName").value("Sam Rivera"))
            .andExpect(jsonPath("$[0].openEngagements").value(3))
            .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void list_asClient_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/staff")).andExpect(status().isForbidden());
    }

    @Test
    void create_returns201() throws Exception {
        when(staffService.create(any())).thenReturn(SAM);

        mockMvc.perform(post("/api/v1/staff").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"sam@taxprep.test","fullName":"Sam Rivera","role":"PREPARER","password":"Welcome2026","capacity":25}
                """))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/api/v1/staff/2"));
    }

    @Test
    void create_clientRoleAndWeakPassword_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/staff").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"x@taxprep.test","fullName":"X","role":"CLIENT","password":"password"}
                """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.role").exists())
            .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    @WithMockUser(roles = "FRONT_DESK")
    void create_asFrontDesk_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/staff").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"sam@taxprep.test","fullName":"Sam Rivera","role":"PREPARER","password":"Welcome2026"}
                """))
            .andExpect(status().isForbidden());
    }

    @Test
    void update_passesTheCaller() throws Exception {
        when(staffService.update(eq(2L), any(), eq("admin@taxprep.test"))).thenReturn(SAM);

        mockMvc.perform(patch("/api/v1/staff/2").contentType(MediaType.APPLICATION_JSON).content("""
                {"capacity":30}
                """))
            .andExpect(status().isOk());
    }

    @Test
    void update_blockedByARule_returns409() throws Exception {
        when(staffService.update(eq(2L), any(), any())).thenThrow(new BusinessRuleException("reassign them first"));

        mockMvc.perform(patch("/api/v1/staff/2").contentType(MediaType.APPLICATION_JSON).content("""
                {"enabled":false}
                """))
            .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "FRONT_DESK")
    void reassign_returnsHowManyMoved() throws Exception {
        when(staffService.reassignAll(2L, 6L)).thenReturn(4);

        mockMvc.perform(post("/api/v1/staff/2/reassign").contentType(MediaType.APPLICATION_JSON).content("""
                {"toPreparerId":6}
                """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.moved").value(4));
    }
}
