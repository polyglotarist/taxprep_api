package com.taxprep.api.integration;

import com.jayway.jsonpath.JsonPath;
import com.taxprep.api.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Real database, real file storage (a temp folder), real Spring context:
 * engagement → checklist from the 1040 template → upload → reject → re-upload → accept/waive → IN_PREP.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@WithMockUser(username = "preparer@taxprep.test", roles = {"PREPARER"})
class DocumentFlowIT {

    @TempDir static Path storageDir;

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("app.storage.dir", storageDir::toString);
    }

    @Autowired MockMvc mockMvc;

    static final byte[] PDF = "%PDF-1.4 W-2 2025".getBytes();

    @Test
    void checklistUploadReviewAndPreparationGate() throws Exception {
        long clientId = id(mockMvc.perform(post("/api/v1/clients").contentType(MediaType.APPLICATION_JSON).content("""
                {"clientType":"INDIVIDUAL","firstName":"Maria","lastName":"Lopez","email":"maria.flow@example.com"}
                """)).andReturn().getResponse().getContentAsString());
        long engagementId = id(mockMvc.perform(post("/api/v1/engagements").contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientId\":" + clientId + ",\"serviceId\":1,\"taxYear\":2025}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());

        String checklist = mockMvc.perform(get("/api/v1/engagements/" + engagementId + "/documents"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.requiredCount").value(3))
            .andExpect(jsonPath("$.items.length()").value(5))
            .andReturn().getResponse().getContentAsString();
        Map<String, Integer> ids = Map.of(
            "W2", idOf(checklist, "W2"), "PHOTO_ID", idOf(checklist, "PHOTO_ID"),
            "PRIOR_YEAR_RETURN", idOf(checklist, "PRIOR_YEAR_RETURN"));

        // W-2: upload, reject, re-upload, accept
        mockMvc.perform(multipart("/api/v1/documents/" + ids.get("W2") + "/file")
                .file(new MockMultipartFile("file", "w2.pdf", "application/pdf", PDF)))
            .andExpect(jsonPath("$.status").value("RECEIVED"));
        review(ids.get("W2"), "{\"decision\":\"REJECT\",\"reason\":\"Blurry\"}", "REJECTED");
        mockMvc.perform(multipart("/api/v1/documents/" + ids.get("W2") + "/file")
                .file(new MockMultipartFile("file", "w2-clear.pdf", "application/pdf", PDF)))
            .andExpect(jsonPath("$.fileName").value("w2-clear.pdf"));
        review(ids.get("W2"), "{\"decision\":\"ACCEPT\"}", "ACCEPTED");
        mockMvc.perform(get("/api/v1/documents/" + ids.get("W2") + "/file"))
            .andExpect(status().isOk())
            .andExpect(content().bytes(PDF));
        try (var files = Files.list(storageDir)) {
            assertThat(files.count()).as("the rejected file was replaced, not kept").isEqualTo(1);
        }

        // Move to AWAITING_DOCS; IN_PREP is blocked until every required item is done
        for (String s : List.of("LETTER_SENT", "SIGNED", "AWAITING_DOCS")) {
            moveTo(engagementId, s).andExpect(status().isOk());
        }
        mockMvc.perform(patch("/api/v1/engagements/" + engagementId + "/preparer")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("fd").roles("FRONT_DESK"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"preparerId\":2}"))
            .andExpect(status().isOk());
        moveTo(engagementId, "IN_PREP").andExpect(status().isConflict());

        mockMvc.perform(multipart("/api/v1/documents/" + ids.get("PHOTO_ID") + "/file")
            .file(new MockMultipartFile("file", "id.pdf", null, PDF)));
        review(ids.get("PHOTO_ID"), "{\"decision\":\"ACCEPT\"}", "ACCEPTED");
        review(ids.get("PRIOR_YEAR_RETURN"), "{\"decision\":\"WAIVE\",\"reason\":\"First year with us\"}", "WAIVED");

        mockMvc.perform(get("/api/v1/engagements/" + engagementId + "/documents"))
            .andExpect(jsonPath("$.percentComplete").value(100))
            .andExpect(jsonPath("$.complete").value(true));
        moveTo(engagementId, "IN_PREP").andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions moveTo(long engagementId, String status) throws Exception {
        return mockMvc.perform(patch("/api/v1/engagements/" + engagementId + "/status")
            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + status + "\"}"));
    }

    private void review(int documentId, String body, String expected) throws Exception {
        mockMvc.perform(patch("/api/v1/documents/" + documentId + "/review")
                .contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value(expected));
    }

    private static long id(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private static int idOf(String checklist, String type) {
        List<Integer> found = JsonPath.read(checklist, "$.items[?(@.documentType == '" + type + "')].id");
        return found.getFirst();
    }
}
