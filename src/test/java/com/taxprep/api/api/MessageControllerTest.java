package com.taxprep.api.api;

import com.taxprep.api.config.JwtConfig;
import com.taxprep.api.config.SecurityConfig;
import com.taxprep.api.controller.MessageController;
import com.taxprep.api.service.MessageService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MessageController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(username = "preparer@taxprep.test", roles = "PREPARER")
class MessageControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean MessageService messageService;

    @Test
    void send_returns201AndPassesTheSender() throws Exception {
        mockMvc.perform(post("/api/v1/engagements/4/messages").contentType(MediaType.APPLICATION_JSON)
                .content("{\"body\":\"Please send your ID\"}"))
            .andExpect(status().isCreated());
        verify(messageService).staffSend(4L, "Please send your ID", "preparer@taxprep.test");
    }

    @Test
    void send_blank_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/engagements/4/messages").contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"  \"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.body").exists());
    }

    @Test
    void threadAndInbox_return200() throws Exception {
        when(messageService.staffThread(4L)).thenReturn(List.of());
        when(messageService.inbox()).thenReturn(List.of());
        mockMvc.perform(get("/api/v1/engagements/4/messages")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/messages/inbox")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "REVIEWER")
    void reviewersReadButDoNotWrite() throws Exception {
        mockMvc.perform(get("/api/v1/engagements/4/messages")).andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/engagements/4/messages").contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Hi\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void clientsUseThePortal() throws Exception {
        mockMvc.perform(get("/api/v1/engagements/4/messages")).andExpect(status().isForbidden());
    }
}
