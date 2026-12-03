package com.taxprep.api.api;

import com.taxprep.api.config.JwtConfig;
import com.taxprep.api.config.SecurityConfig;
import com.taxprep.api.controller.ReviewController;
import com.taxprep.api.service.ReviewService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReviewController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(username = "reviewer@taxprep.test", roles = "REVIEWER")
class ReviewControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean ReviewService reviewService;

    @Test
    void queue_returns200() throws Exception {
        when(reviewService.queue()).thenReturn(List.of());
        mockMvc.perform(get("/api/v1/reviews/queue")).andExpect(status().isOk());
    }

    @Test
    void rounds_returns200() throws Exception {
        when(reviewService.rounds(10L)).thenReturn(List.of());
        mockMvc.perform(get("/api/v1/engagements/10/reviews")).andExpect(status().isOk());
    }

    @Test
    void approve_withoutBody_passesTheReviewer() throws Exception {
        mockMvc.perform(post("/api/v1/engagements/10/review/approve")).andExpect(status().isOk());
        verify(reviewService).approve(10L, null, "reviewer@taxprep.test");
    }

    @Test
    void sendBack_passesComments() throws Exception {
        mockMvc.perform(post("/api/v1/engagements/10/review/send-back").contentType(MediaType.APPLICATION_JSON)
                .content("{\"comments\":\"Fix line 7\"}"))
            .andExpect(status().isOk());
        verify(reviewService).sendBack(10L, "Fix line 7", "reviewer@taxprep.test");
    }

    @Test
    @WithMockUser(roles = "PREPARER")
    void approve_asPreparer_returns403() throws Exception {
        mockMvc.perform(post("/api/v1/engagements/10/review/approve")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void queue_asClient_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/reviews/queue")).andExpect(status().isForbidden());
    }
}
