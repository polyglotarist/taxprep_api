package com.taxprep.api.integration;

import com.taxprep.api.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The bundled Angular app (a stand-in index.html in test resources) is served without a token; the API is not. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SpaFallbackIT {

    @Autowired MockMvc mockMvc;

    @Test
    void appRoutesGetIndexHtmlWithoutAToken() throws Exception {
        // "/" is Spring Boot's welcome page: a forward to index.html, which MockMvc records but does not follow
        mockMvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
        for (String path : new String[]{"/login", "/board", "/engagements/5", "/clients/12", "/portal"}) {
            mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<app-root>")));
        }
    }

    @Test
    void demoInfoIsPublicAndOffOutsideTheDemoProfile() throws Exception {
        mockMvc.perform(get("/api/v1/demo-info"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.demo").value(false))
            .andExpect(jsonPath("$.maxUploadMb").value(10));
    }

    @Test
    void missingFilesStay404() throws Exception {
        mockMvc.perform(get("/main-missing.js")).andExpect(status().isNotFound());
    }

    @Test
    void apiStillNeedsATokenAndIsNeverTheApp() throws Exception {
        mockMvc.perform(get("/api/v1/clients")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/does-not-exist")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
