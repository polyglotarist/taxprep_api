package com.taxprep.api.integration;

import com.taxprep.api.TestcontainersConfiguration;
import com.taxprep.api.config.DemoReset;
import com.taxprep.api.repository.ClientRepository;
import com.taxprep.api.storage.DatabaseFileStorage;
import com.taxprep.api.storage.FileStorage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The public demo profile against its own PostgreSQL container: demo data is seeded, files live in the database,
 * and a reset (always due here, reset-after = 0) throws away whatever testers added.
 */
@SpringBootTest(properties = {
    "app.jwt.secret=dGVzdC1zZWNyZXQtZm9yLWxvY2FsLWFuZC1jaS0zMmI=",
    "app.demo.reset-after=PT0S",
})
@ActiveProfiles("demo")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DemoProfileIT {

    @Autowired MockMvc mockMvc;
    @Autowired DemoReset demoReset;
    @Autowired ClientRepository clientRepository;
    @Autowired FileStorage storage;
    @Autowired JdbcTemplate jdbc;

    @Test
    void seedsTheDemoAndResetsItBackToTheSameState() throws Exception {
        assertThat(storage).isInstanceOf(DatabaseFileStorage.class);
        long seededClients = clientRepository.count();
        long seededFiles = storedFiles();
        assertThat(seededClients).isPositive();
        assertThat(seededFiles).isPositive();

        // A tester's upload goes into the database and can be read back
        String key = storage.store(new ByteArrayInputStream("tester upload".getBytes()));
        assertThat(storage.load(key).getContentAsByteArray()).isEqualTo("tester upload".getBytes());
        assertThat(storedFiles()).isEqualTo(seededFiles + 1);

        demoReset.hourly();

        assertThat(storedFiles()).isEqualTo(seededFiles);
        assertThat(clientRepository.count()).isEqualTo(seededClients);
        assertThatThrownBy(() -> storage.load(key)).hasMessageContaining("missing");
    }

    @Test
    void demoInfoIsPublicAndSaysWhenTheDataIsReset() throws Exception {
        mockMvc.perform(get("/api/v1/demo-info"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.demo").value(true))
            .andExpect(jsonPath("$.maxUploadMb").value(2))
            .andExpect(jsonPath("$.nextResetAt").isNotEmpty());
    }

    @Test
    void demoUsersCanSignIn() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/login")
                .contentType("application/json")
                .content("{\"email\":\"client@taxprep.test\",\"password\":\"Admin123!\"}"))
            .andExpect(status().isOk());
    }

    private long storedFiles() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM stored_file", Long.class);
    }
}
