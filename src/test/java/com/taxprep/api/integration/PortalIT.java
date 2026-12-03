package com.taxprep.api.integration;

import com.jayway.jsonpath.JsonPath;
import com.taxprep.api.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Two clients with portal logins, real database and security rules:
 * each one sees and touches only their own data; everything else is 404.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class PortalIT {

    @TempDir static java.nio.file.Path storageDir;

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("app.storage.dir", storageDir::toString);
    }

    static final RequestPostProcessor FRONT_DESK = user("fd@taxprep.test").roles("FRONT_DESK");
    static final RequestPostProcessor PREPARER = user("preparer@taxprep.test").roles("PREPARER");

    @Autowired MockMvc mockMvc;

    String aliceLogin;
    String bobLogin;
    long aliceEngagement;
    long bobEngagement;

    @BeforeEach
    void twoClientsWithPortalAccess() throws Exception {
        String run = UUID.randomUUID().toString().substring(0, 8);
        aliceLogin = "alice-" + run + "@example.com";
        bobLogin = "bob-" + run + "@example.com";
        long alice = client("Alice", "Ng", aliceLogin);
        long bob = client("Bob", "Ray", bobLogin);
        aliceEngagement = engagement(alice);
        bobEngagement = engagement(bob);
        grant(alice, aliceLogin);
        grant(bob, bobLogin);
    }

    @Test
    void clientSeesOnlyOwnWork() throws Exception {
        mockMvc.perform(get("/api/v1/portal/me").with(as(aliceLogin)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.displayName").value("Alice Ng"))
            .andExpect(jsonPath("$.notes").doesNotExist());
        mockMvc.perform(get("/api/v1/portal/engagements").with(as(aliceLogin)))
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].id").value(aliceEngagement))
            .andExpect(jsonPath("$[0].notes").doesNotExist())
            .andExpect(jsonPath("$[0].preparerEmail").doesNotExist());

        mockMvc.perform(get("/api/v1/portal/engagements/" + bobEngagement + "/documents").with(as(aliceLogin)))
            .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/portal/engagements/" + bobEngagement + "/sign").with(as(aliceLogin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Bob Ray\"}"))
            .andExpect(status().isNotFound());

        int bobDocument = firstDocument(bobEngagement, bobLogin);
        mockMvc.perform(multipart("/api/v1/portal/documents/" + bobDocument + "/file").with(as(aliceLogin))
                .file(new MockMultipartFile("file", "x.pdf", null, "%PDF-1.4".getBytes())))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/portal/documents/" + bobDocument + "/file").with(as(aliceLogin)))
            .andExpect(status().isNotFound());
    }

    @Test
    void clientSignsUploadsAndSeesIssuedInvoicesOnly() throws Exception {
        mockMvc.perform(patch("/api/v1/engagements/" + aliceEngagement + "/status").with(PREPARER)
            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"LETTER_SENT\"}")).andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/portal/engagements/" + aliceEngagement + "/sign").with(as(aliceLogin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"alice  ng\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SIGNED"));
        mockMvc.perform(get("/api/v1/engagements/" + aliceEngagement + "/history").with(PREPARER))
            .andExpect(jsonPath("$[-1].changedBy").value(aliceLogin))
            .andExpect(jsonPath("$[-1].note").value("Engagement letter signed electronically by Alice Ng"));

        int document = firstDocument(aliceEngagement, aliceLogin);
        mockMvc.perform(multipart("/api/v1/portal/documents/" + document + "/file").with(as(aliceLogin))
                .file(new MockMultipartFile("file", "w2.pdf", null, "%PDF-1.4 W-2".getBytes())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("RECEIVED"));
        mockMvc.perform(get("/api/v1/portal/engagements").with(as(aliceLogin)))
            .andExpect(jsonPath("$[0].documentsRequired").value(3))
            .andExpect(jsonPath("$[0].documentsDone").value(0))
            .andExpect(jsonPath("$[0].documentsNeededFromYou").value(2));

        String invoice = mockMvc.perform(post("/api/v1/invoices").with(FRONT_DESK)
                .contentType(MediaType.APPLICATION_JSON).content("{\"engagementId\":" + aliceEngagement + "}"))
            .andReturn().getResponse().getContentAsString();
        mockMvc.perform(get("/api/v1/portal/invoices").with(as(aliceLogin))).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post("/api/v1/invoices/" + JsonPath.read(invoice, "$.id") + "/issue").with(FRONT_DESK));
        mockMvc.perform(get("/api/v1/portal/invoices").with(as(aliceLogin)))
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].payments").doesNotExist());
    }

    @Test
    void messagesStayInTheirThreadAndShowUnreadCounts() throws Exception {
        mockMvc.perform(post("/api/v1/engagements/" + aliceEngagement + "/messages").with(PREPARER)
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Please send your W-2\"}"))
            .andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/portal/engagements").with(as(aliceLogin)))
            .andExpect(jsonPath("$[0].unreadMessages").value(1));
        mockMvc.perform(get("/api/v1/portal/engagements/" + aliceEngagement + "/messages").with(as(aliceLogin)))
            .andExpect(jsonPath("$[0].body").value("Please send your W-2"))
            .andExpect(jsonPath("$[0].senderEmail").doesNotExist());
        mockMvc.perform(get("/api/v1/portal/engagements").with(as(aliceLogin)))
            .andExpect(jsonPath("$[0].unreadMessages").value(0));

        mockMvc.perform(post("/api/v1/portal/engagements/" + aliceEngagement + "/messages").with(as(aliceLogin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Uploading tonight\"}"))
            .andExpect(status().isCreated());
        mockMvc.perform(get("/api/v1/messages/inbox").with(PREPARER))
            .andExpect(jsonPath("$[?(@.engagementId == " + aliceEngagement + ")].unread").value(1));

        // Bob can neither read nor write in Alice's thread
        mockMvc.perform(get("/api/v1/portal/engagements/" + aliceEngagement + "/messages").with(as(bobLogin)))
            .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/portal/engagements/" + aliceEngagement + "/messages").with(as(bobLogin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"hi\"}"))
            .andExpect(status().isNotFound());
    }

    @Test
    void clientsBookAndCancelOnlyTheirOwnAppointments() throws Exception {
        mockMvc.perform(patch("/api/v1/engagements/" + aliceEngagement + "/preparer").with(FRONT_DESK)
            .contentType(MediaType.APPLICATION_JSON).content("{\"preparerId\":2}")).andExpect(status().isOk());
        java.time.LocalDate day = java.time.LocalDate.now(java.time.ZoneId.of("America/New_York")).plusDays(1);
        while (day.getDayOfWeek().getValue() > 5) {
            day = day.plusDays(1);
        }
        String slots = mockMvc.perform(get("/api/v1/portal/engagements/" + aliceEngagement + "/slots")
                .param("date", day.toString()).with(as(aliceLogin)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String start = JsonPath.read(slots, "$[0]");

        String booked = mockMvc.perform(post("/api/v1/portal/engagements/" + aliceEngagement + "/appointments").with(as(aliceLogin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"startsAt\":\"" + start + "\",\"minutes\":30,\"topic\":\"Questions\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("BOOKED"))
            .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(booked, "$.id");

        // The slot is gone, Bob can't see or cancel it, and nobody can take it
        mockMvc.perform(get("/api/v1/portal/engagements/" + aliceEngagement + "/slots").param("date", day.toString()).with(as(aliceLogin)))
            .andExpect(jsonPath("$[0]").value(org.hamcrest.Matchers.not(start)));
        mockMvc.perform(get("/api/v1/portal/appointments").with(as(bobLogin))).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(post("/api/v1/portal/appointments/" + id + "/cancel").with(as(bobLogin))).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/portal/engagements/" + bobEngagement + "/appointments").with(as(aliceLogin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"startsAt\":\"" + start + "\",\"minutes\":30,\"topic\":\"x\"}"))
            .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/portal/appointments/" + id + "/cancel").with(as(aliceLogin)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELED"));
    }

    @Test
    void turnedOffAccessStopsAnExistingSession() throws Exception {
        long alice = ((Number) JsonPath.read(mockMvc.perform(get("/api/v1/engagements/" + aliceEngagement).with(PREPARER))
            .andReturn().getResponse().getContentAsString(), "$.clientId")).longValue();
        mockMvc.perform(delete("/api/v1/clients/" + alice + "/portal-access").with(FRONT_DESK))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.portalEmail").doesNotExist());
        mockMvc.perform(get("/api/v1/portal/engagements").with(as(aliceLogin))).andExpect(status().isForbidden());
    }

    @Test
    void staffAndClientsStayOnTheirOwnSide() throws Exception {
        mockMvc.perform(get("/api/v1/portal/me").with(FRONT_DESK)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/clients").with(as(aliceLogin))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/staff").with(as(aliceLogin))).andExpect(status().isForbidden());
    }

    private static RequestPostProcessor as(String login) {
        return user(login).roles("CLIENT");
    }

    private long client(String first, String last, String email) throws Exception {
        String body = mockMvc.perform(post("/api/v1/clients").with(FRONT_DESK).contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientType\":\"INDIVIDUAL\",\"firstName\":\"%s\",\"lastName\":\"%s\",\"email\":\"%s\",\"notes\":\"internal only\"}"
                    .formatted(first, last, email)))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long engagement(long clientId) throws Exception {
        String body = mockMvc.perform(post("/api/v1/engagements").with(FRONT_DESK).contentType(MediaType.APPLICATION_JSON)
                .content("{\"clientId\":" + clientId + ",\"serviceId\":1,\"taxYear\":2025,\"notes\":\"internal only\"}"))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void grant(long clientId, String login) throws Exception {
        mockMvc.perform(post("/api/v1/clients/" + clientId + "/portal-access").with(FRONT_DESK)
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + login + "\",\"password\":\"Welcome2026\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.portalEmail").value(login));
    }

    private int firstDocument(long engagementId, String owner) throws Exception {
        String body = mockMvc.perform(get("/api/v1/portal/engagements/" + engagementId + "/documents").with(as(owner)))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(body, "$[*].id");
        return ids.getFirst();
    }
}
