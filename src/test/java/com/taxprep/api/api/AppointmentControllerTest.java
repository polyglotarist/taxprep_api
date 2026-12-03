package com.taxprep.api.api;

import com.taxprep.api.config.JwtConfig;
import com.taxprep.api.config.SecurityConfig;
import com.taxprep.api.controller.AppointmentController;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.service.AppointmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AppointmentController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(username = "front_desk@taxprep.test", roles = "FRONT_DESK")
class AppointmentControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean AppointmentService appointmentService;

    @Test
    void searchWithDates() throws Exception {
        when(appointmentService.search(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 14), 2L, null, false)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/appointments").param("from", "2026-12-07").param("to", "2026-12-14").param("preparerId", "2"))
            .andExpect(status().isOk());
    }

    @Test
    void slots() throws Exception {
        when(appointmentService.freeSlots(2L, LocalDate.of(2026, 12, 7), 60)).thenReturn(List.of(Instant.parse("2026-12-07T14:00:00Z")));

        mockMvc.perform(get("/api/v1/appointments/slots").param("preparerId", "2").param("date", "2026-12-07").param("minutes", "60"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0]").value("2026-12-07T14:00:00Z"));
    }

    @Test
    void book_missingFields_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/appointments").contentType(MediaType.APPLICATION_JSON).content("{\"topic\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.clientId").exists())
            .andExpect(jsonPath("$.fieldErrors.startsAt").exists());
    }

    @Test
    void book_doubleBooked_returns409() throws Exception {
        when(appointmentService.book(any(), eq("front_desk@taxprep.test"))).thenThrow(new BusinessRuleException("already has an appointment"));

        mockMvc.perform(post("/api/v1/appointments").contentType(MediaType.APPLICATION_JSON).content("""
                {"clientId":1,"preparerId":2,"startsAt":"2026-12-07T15:00:00Z","minutes":30,"topic":"Draft review"}
                """))
            .andExpect(status().isConflict());
    }

    @Test
    void cancel() throws Exception {
        mockMvc.perform(post("/api/v1/appointments/5/cancel")).andExpect(status().isOk());
        verify(appointmentService).cancel(5L, "front_desk@taxprep.test");
    }

    @Test
    @WithMockUser(roles = "REVIEWER")
    void reviewersOnlyLook() throws Exception {
        mockMvc.perform(post("/api/v1/appointments/5/cancel")).andExpect(status().isForbidden());
    }
}
