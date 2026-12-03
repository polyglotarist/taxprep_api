package com.taxprep.api.api;

import com.taxprep.api.config.JwtConfig;
import com.taxprep.api.config.SecurityConfig;
import com.taxprep.api.controller.StaffController;
import com.taxprep.api.entity.AppUser;
import com.taxprep.api.enums.Role;
import com.taxprep.api.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.EnumSet;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StaffController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(roles = "FRONT_DESK")
class StaffControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean AppUserRepository userRepository;

    static AppUser preparer() {
        AppUser u = new AppUser();
        u.setId(2L);
        u.setEmail("preparer@taxprep.test");
        u.setRole(Role.PREPARER);
        return u;
    }

    @Test
    void listPreparers() throws Exception {
        when(userRepository.findByRoleInOrderByEmailAsc(EnumSet.of(Role.PREPARER))).thenReturn(List.of(preparer()));

        mockMvc.perform(get("/api/v1/staff").param("role", "PREPARER"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].email").value("preparer@taxprep.test"))
            .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
    }

    @Test
    void listAll_neverIncludesClients() throws Exception {
        when(userRepository.findByRoleInOrderByEmailAsc(any())).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/staff")).andExpect(status().isOk());

        verify(userRepository).findByRoleInOrderByEmailAsc(argThat(roles -> roles.size() == 4 && !roles.contains(Role.CLIENT)));
    }

    @Test
    void askingForClients_returnsNothing() throws Exception {
        mockMvc.perform(get("/api/v1/staff").param("role", "CLIENT"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));
        verify(userRepository, never()).findByRoleInOrderByEmailAsc(any());
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void asClient_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/staff")).andExpect(status().isForbidden());
    }
}
