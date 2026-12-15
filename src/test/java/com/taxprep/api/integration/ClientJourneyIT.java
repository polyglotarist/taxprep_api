package com.taxprep.api.integration;

import com.taxprep.api.TestcontainersConfiguration;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

/**
 * End to end over real HTTP: a real server on a random port, PostgreSQL in a container, logins that issue real
 * JWTs, and real multipart uploads. One test walks a tax return from a new client to an accepted, paid return,
 * switching between front desk, preparer, reviewer and the client's own portal login.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ClientJourneyIT {

    @TempDir static Path storageDir;

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("app.storage.dir", storageDir::toString);
    }

    @LocalServerPort int port;

    static final byte[] PDF = "%PDF-1.4\n% journey test document\n".getBytes(StandardCharsets.US_ASCII);
    final short taxYear = (short) (Year.now().getValue() - 1);

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.basePath = "/api/v1";
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
    }

    private static String login(String email, String password) {
        return given().contentType(ContentType.JSON)
            .body(Map.of("email", email, "password", password))
            .post("/auth/login")
            .then().statusCode(200)
            .extract().path("accessToken");
    }

    private static RequestSpecification as(String token) {
        return given().auth().oauth2(token).contentType(ContentType.JSON);
    }

    private static void move(String token, long engagementId, String status, int expected) {
        as(token).body(Map.of("status", status)).patch("/engagements/" + engagementId + "/status")
            .then().statusCode(expected);
    }

    @Test
    void newClientToAcceptedAndPaidReturn() {
        String desk = login("front_desk@taxprep.test", "Admin123!");
        String preparer = login("preparer@taxprep.test", "Admin123!");
        String reviewer = login("reviewer@taxprep.test", "Admin123!");
        String run = UUID.randomUUID().toString().substring(0, 8);
        String clientLogin = "journey-" + run + "@example.com";

        // 1. Front desk onboards the client, opens a 1040 and assigns the preparer
        long clientId = as(desk)
            .body(Map.of("clientType", "INDIVIDUAL", "firstName", "Journey", "lastName", "Tester",
                "email", clientLogin, "taxIdLast4", "1234", "notes", "Prefers phone calls"))
            .post("/clients")
            .then().statusCode(201)
            .body("maskedTaxId", equalTo("***-**-1234"))
            .extract().jsonPath().getLong("id");
        long serviceId = as(desk).get("/services?active=true&size=50")
            .then().statusCode(200)
            .extract().jsonPath().getLong("content.find { it.code == '1040' }.id");
        long preparerId = as(desk).get("/staff?role=PREPARER")
            .then().statusCode(200)
            .extract().jsonPath().getLong("find { it.email == 'preparer@taxprep.test' }.id");
        JsonPath engagement = as(desk)
            .body(Map.of("clientId", clientId, "serviceId", serviceId, "taxYear", taxYear, "preparerId", preparerId))
            .post("/engagements")
            .then().statusCode(201)
            .body("status", equalTo("DRAFT"))
            .body("dueDate", not(nullValue()))
            .extract().jsonPath();
        long engagementId = engagement.getLong("id");

        // 2. Front desk gives the client a portal login; the client signs in with it
        as(desk).body(Map.of("email", clientLogin, "password", "Journey2026"))
            .post("/clients/" + clientId + "/portal-access")
            .then().statusCode(200).body("portalEmail", equalTo(clientLogin));
        String client = login(clientLogin, "Journey2026");

        // 3. Engagement letter: preparer sends it, the client signs it in the portal
        move(preparer, engagementId, "LETTER_SENT", 200);
        as(client).body(Map.of("fullName", "journey tester"))
            .post("/portal/engagements/" + engagementId + "/sign")
            .then().statusCode(200).body("status", equalTo("SIGNED"));

        // 4. Waiting for documents; preparation is refused while required ones are open
        move(preparer, engagementId, "AWAITING_DOCS", 200);
        move(preparer, engagementId, "IN_PREP", 409);

        // 5. The client uploads the required documents from the portal
        List<Map<String, Object>> documents = as(client).get("/portal/engagements/" + engagementId + "/documents")
            .then().statusCode(200)
            .body("[0]", not(hasKey("notes")))
            .extract().jsonPath().getList("findAll { it.required }");
        for (Map<String, Object> d : documents) {
            given().auth().oauth2(client)
                .multiPart("file", d.get("documentType") + ".pdf", PDF, "application/pdf")
                .post("/portal/documents/" + d.get("id") + "/file")
                .then().statusCode(200).body("status", equalTo("RECEIVED"));
        }
        as(client).get("/portal/engagements")
            .then().body("find { it.id == " + engagementId + " }.documentsNeededFromYou", equalTo(0));

        // 6. Preparer rejects one, the client re-uploads it, then everything is accepted
        int firstId = (Integer) documents.getFirst().get("id");
        as(preparer).body(Map.of("decision", "REJECT", "reason", "Page 2 is missing"))
            .patch("/documents/" + firstId + "/review")
            .then().statusCode(200);
        as(client).get("/portal/engagements/" + engagementId + "/documents")
            .then().body("find { it.id == " + firstId + " }.rejectionReason", equalTo("Page 2 is missing"));
        given().auth().oauth2(client).multiPart("file", "fixed.pdf", PDF, "application/pdf")
            .post("/portal/documents/" + firstId + "/file")
            .then().statusCode(200);
        for (Map<String, Object> d : documents) {
            as(preparer).body(Map.of("decision", "ACCEPT"))
                .patch("/documents/" + d.get("id") + "/review")
                .then().statusCode(200).body("status", equalTo("ACCEPTED"));
        }
        as(preparer).get("/engagements/" + engagementId + "/documents")
            .then().body("percentComplete", equalTo(100));

        // 7. Preparation, review (sent back once), filing, acceptance
        move(preparer, engagementId, "IN_PREP", 200);
        move(preparer, engagementId, "IN_REVIEW", 409);                  // the result is missing
        as(preparer).body(Map.of("amount", 1840)).patch("/engagements/" + engagementId + "/result")
            .then().statusCode(200).body("resultAmount", equalTo(1840));
        move(preparer, engagementId, "IN_REVIEW", 200);
        move(reviewer, engagementId, "READY_TO_FILE", 409);              // only through the review actions
        as(preparer).body(Map.of()).post("/engagements/" + engagementId + "/review/approve")
            .then().statusCode(403);                                      // preparers don't review
        as(reviewer).body(Map.of("comments", " ")).post("/engagements/" + engagementId + "/review/send-back")
            .then().statusCode(409);                                      // sending back needs comments
        as(reviewer).body(Map.of("comments", "Missing the 1099-INT interest"))
            .post("/engagements/" + engagementId + "/review/send-back")
            .then().statusCode(200).body("status", equalTo("IN_PREP"));
        move(preparer, engagementId, "IN_REVIEW", 200);
        as(reviewer).get("/reviews/queue")
            .then().statusCode(200).body("find { it.engagementId == " + engagementId + " }.round", equalTo(2));
        as(reviewer).body(Map.of("comments", "Fixed, thanks")).post("/engagements/" + engagementId + "/review/approve")
            .then().statusCode(200).body("status", equalTo("READY_TO_FILE"));
        as(preparer).get("/engagements/" + engagementId + "/reviews")
            .then().statusCode(200)
            .body("decision", equalTo(List.of("RETURNED", "APPROVED")))
            .body("[0].comments", equalTo("Missing the 1099-INT interest"))
            .body("[1].reviewedBy", equalTo("reviewer@taxprep.test"));

        // 8. Billing: the draft is hidden from the client; filing needs their signature and issues the invoice
        long invoiceId = as(desk).body(Map.of("engagementId", engagementId))
            .post("/invoices")
            .then().statusCode(201)
            .extract().jsonPath().getLong("id");
        as(preparer).body(Map.of("lineType", "EXTRA", "description", "Schedule D", "quantity", 1, "unitPrice", 60))
            .post("/invoices/" + invoiceId + "/lines")
            .then().statusCode(200).body("total", equalTo(335.0f));
        as(client).get("/portal/invoices").then().statusCode(200).body("$", hasSize(0));
        move(preparer, engagementId, "FILED", 409);
        as(desk).post("/engagements/" + engagementId + "/paper-signature").then().statusCode(200);
        move(preparer, engagementId, "FILED", 200);
        move(preparer, engagementId, "ACCEPTED", 200);
        as(client).get("/portal/invoices").then().body("[0].balance", equalTo(335.0f));
        as(desk).body(Map.of("amount", 200, "method", "CARD", "reference", "4242"))
            .post("/invoices/" + invoiceId + "/payments").then().statusCode(200).body("status", equalTo("ISSUED"));
        as(desk).body(Map.of("amount", 135, "method", "CHECK", "reference", "1001"))
            .post("/invoices/" + invoiceId + "/payments").then().statusCode(200).body("status", equalTo("PAID"));
        as(client).get("/portal/invoices").then().body("[0].status", equalTo("PAID")).body("[0].balance", equalTo(0.0f));

        // 9. The history tells the story, including the client's own signature
        as(reviewer).get("/engagements/" + engagementId + "/history")
            .then().statusCode(200)
            .body("toStatus", hasItem("ACCEPTED"))
            .body("find { it.toStatus == 'SIGNED' }.changedBy", equalTo(clientLogin))
            .body("find { it.toStatus == 'SIGNED' }.note", containsString("Journey Tester"));
        as(client).get("/portal/engagements")
            .then().body("find { it.id == " + engagementId + " }.status", equalTo("ACCEPTED"));
    }

    @Test
    void portalLoginsCannotReachStaffDataOrEachOther() {
        String desk = login("front_desk@taxprep.test", "Admin123!");
        String run = UUID.randomUUID().toString().substring(0, 8);
        long[] engagementOf = new long[2];
        String[] tokens = new String[2];
        for (int i = 0; i < 2; i++) {
            String email = "neighbour" + i + "-" + run + "@example.com";
            long clientId = as(desk).body(Map.of("clientType", "INDIVIDUAL", "firstName", "Neighbour", "lastName", "No" + i, "email", email))
                .post("/clients").then().statusCode(201).extract().jsonPath().getLong("id");
            engagementOf[i] = as(desk).body(Map.of("clientId", clientId, "serviceId", 1, "taxYear", taxYear))
                .post("/engagements").then().statusCode(201).extract().jsonPath().getLong("id");
            as(desk).body(Map.of("email", email, "password", "Neighbour2026"))
                .post("/clients/" + clientId + "/portal-access").then().statusCode(200);
            tokens[i] = login(email, "Neighbour2026");
        }

        as(tokens[0]).get("/portal/engagements/" + engagementOf[1] + "/documents").then().statusCode(404);
        as(tokens[0]).get("/engagements/" + engagementOf[1]).then().statusCode(403);
        as(tokens[0]).get("/clients").then().statusCode(403);
        as(tokens[1]).get("/portal/engagements").then().statusCode(200).body("id", equalTo(List.of((int) engagementOf[1])));
        given().get("/portal/me").then().statusCode(401);
    }
}
