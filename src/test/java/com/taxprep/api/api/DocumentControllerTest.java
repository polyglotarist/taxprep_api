package com.taxprep.api.api;

import com.taxprep.api.config.JwtConfig;
import com.taxprep.api.config.SecurityConfig;
import com.taxprep.api.controller.DocumentController;
import com.taxprep.api.dto.response.ChecklistResponse;
import com.taxprep.api.dto.response.DocumentResponse;
import com.taxprep.api.enums.DocumentStatus;
import com.taxprep.api.enums.DocumentType;
import com.taxprep.api.enums.ReviewDecision;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.service.DocumentService;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DocumentController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@WithMockUser(username = "preparer@taxprep.test", roles = "PREPARER")
class DocumentControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean DocumentService documentService;

    static DocumentResponse doc(DocumentStatus status) {
        return new DocumentResponse(5L, 10L, DocumentType.W2, "W-2", true, status, null, "w2.pdf",
            "application/pdf", 11L, null, null, null, null);
    }

    @Test
    void checklist_returns200() throws Exception {
        when(documentService.checklist(10L)).thenReturn(
            new ChecklistResponse(10L, List.of(doc(DocumentStatus.REQUESTED)), 1, 0, 0, false));

        mockMvc.perform(get("/api/v1/engagements/10/documents"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.percentComplete").value(0))
            .andExpect(jsonPath("$.items[0].documentType").value("W2"));
    }

    @Test
    @WithMockUser(roles = "CLIENT")
    void checklist_asClient_returns403() throws Exception {
        mockMvc.perform(get("/api/v1/engagements/10/documents")).andExpect(status().isForbidden());
    }

    @Test
    void addItem_returns201() throws Exception {
        when(documentService.addItem(eq(10L), any())).thenReturn(doc(DocumentStatus.REQUESTED));

        mockMvc.perform(post("/api/v1/engagements/10/documents").contentType(MediaType.APPLICATION_JSON).content("""
                {"documentType":"OTHER","description":"Closing statement","required":true}
                """))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/api/v1/documents/5"));
    }

    @Test
    void addItem_withoutDescription_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/engagements/10/documents").contentType(MediaType.APPLICATION_JSON).content("""
                {"documentType":"OTHER","description":""}
                """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.description").exists());
    }

    @Test
    void upload_passesFileAndCaller() throws Exception {
        when(documentService.upload(eq(5L), any(), eq("preparer@taxprep.test"))).thenReturn(doc(DocumentStatus.RECEIVED));

        mockMvc.perform(multipart("/api/v1/documents/5/file")
                .file(new MockMultipartFile("file", "w2.pdf", "application/pdf", "%PDF-1.4".getBytes())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RECEIVED"));
    }

    @Test
    void upload_rejectedType_returns409() throws Exception {
        when(documentService.upload(eq(5L), any(), any())).thenThrow(new BusinessRuleException("Only PDF, JPEG and PNG"));

        mockMvc.perform(multipart("/api/v1/documents/5/file")
                .file(new MockMultipartFile("file", "x.exe", null, "MZ".getBytes())))
            .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser(roles = "REVIEWER")
    void upload_asReviewer_returns403() throws Exception {
        mockMvc.perform(multipart("/api/v1/documents/5/file")
                .file(new MockMultipartFile("file", "w2.pdf", null, "%PDF-1.4".getBytes())))
            .andExpect(status().isForbidden());
    }

    @Test
    void download_sendsAttachmentWithSafeHeaders() throws Exception {
        when(documentService.download(5L)).thenReturn(new DocumentService.StoredFile(
            new ByteArrayResource("%PDF-1.4".getBytes()), "Maria W-2.pdf", "application/pdf", 8));

        mockMvc.perform(get("/api/v1/documents/5/file"))
            .andExpect(status().isOk())
            .andExpect(content().contentType("application/pdf"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment;")))
            .andExpect(content().bytes("%PDF-1.4".getBytes()));
    }

    @Test
    @WithMockUser(username = "reviewer@taxprep.test", roles = "REVIEWER")
    void review_reject_returns200() throws Exception {
        when(documentService.review(eq(5L), argThat(r -> r.decision() == ReviewDecision.REJECT), eq("reviewer@taxprep.test")))
            .thenReturn(doc(DocumentStatus.REJECTED));

        mockMvc.perform(patch("/api/v1/documents/5/review").contentType(MediaType.APPLICATION_JSON).content("""
                {"decision":"REJECT","reason":"Page 2 missing"}
                """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REJECTED"));
    }

    @Test
    void review_rejectWithoutReason_returns400() throws Exception {
        mockMvc.perform(patch("/api/v1/documents/5/review").contentType(MediaType.APPLICATION_JSON).content("""
                {"decision":"REJECT"}
                """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.reason").value("is required when rejecting"));
    }

    @Test
    @WithMockUser(roles = "FRONT_DESK")
    void review_asFrontDesk_returns403() throws Exception {
        mockMvc.perform(patch("/api/v1/documents/5/review").contentType(MediaType.APPLICATION_JSON).content("""
                {"decision":"ACCEPT"}
                """))
            .andExpect(status().isForbidden());
    }
}
