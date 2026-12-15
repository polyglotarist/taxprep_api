package com.taxprep.api.integration;

import com.taxprep.api.TestcontainersConfiguration;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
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
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

/** A stranger finds the firm, and ends as a client with a filed and paid return. Nobody on staff types in their data. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class NewClientJourneyIT {

    @TempDir static Path storageDir;

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("app.storage.dir", storageDir::toString);
    }

    @LocalServerPort int port;

    static final byte[] PDF = "%PDF-1.4\n% journey test document\n".getBytes(StandardCharsets.US_ASCII);
    final int taxYear = Year.now().getValue() - 1;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.basePath = "/api/v1";
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
    }

    private static RequestSpecification as(String token) {
        return given().auth().oauth2(token).contentType(ContentType.JSON);
    }

    private static String staff(String role) {
        return given().contentType(ContentType.JSON).body(Map.of("email", role + "@taxprep.test", "password", "Admin123!"))
            .post("/auth/login").then().statusCode(200).extract().path("accessToken");
    }

    private static Map<String, Object> account(String email) {
        return Map.of("clientType", "INDIVIDUAL", "firstName", "Nora", "lastName", "Newcomer", "email", email,
            "password", "Welcome2026");
    }

    private static String signUp(String email) {
        return given().contentType(ContentType.JSON).body(account(email)).post("/auth/sign-up")
            .then().statusCode(201).extract().path("accessToken");
    }

    private static String newEmail() {
        return "nora-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    private static void move(String token, long engagementId, String status, int expected) {
        as(token).body(Map.of("status", status)).patch("/engagements/" + engagementId + "/status").then().statusCode(expected);
    }

    private static int serviceId(String code) {
        return given().get("/public/services").then().statusCode(200)
            .extract().path("find { it.code == '" + code + "' }.id");
    }

    @Test
    void strangerToFiledAndPaid() {
        String desk = staff("front_desk");
        String preparer = staff("preparer");
        String reviewer = staff("reviewer");

        // 1. The public site shows services and prices without signing in; extensions are not for new clients
        given().get("/public/services").then().statusCode(200)
            .body("code", hasItem("1040")).body("code", not(hasItem("4868"))).body("code", not(hasItem("7004")));

        // 2. They create an account and are signed in
        String email = newEmail();
        String client = signUp(email.toUpperCase());
        as(client).get("/portal/me").then().statusCode(200).body("displayName", equalTo("Nora Newcomer")).body("email", equalTo(email));
        as(client).get("/portal/engagements").then().body("$", hasSize(0));

        // 3. They ask for an estimate; asking twice is refused
        Map<String, Object> ask = Map.of("serviceId", serviceId("1040"), "taxYear", taxYear, "details", "One W-2 and a rental");
        int estimateId = as(client).body(ask).post("/portal/estimates")
            .then().statusCode(201).body("status", equalTo("NEW")).body("quotedFee", nullValue()).extract().path("id");
        as(client).body(ask).post("/portal/estimates").then().statusCode(409);
        as(client).post("/portal/estimates/" + estimateId + "/accept").then().statusCode(409);   // no price yet

        // 4. The front desk answers with a price and a preparer
        int preparerId = as(desk).get("/staff?role=PREPARER").then().extract().path("find { it.email == 'preparer@taxprep.test' }.id");
        as(desk).get("/estimates").then().statusCode(200).body("find { it.id == " + estimateId + " }.details", equalTo("One W-2 and a rental"));
        as(desk).body(Map.of("fee", 0, "preparerId", preparerId)).post("/estimates/" + estimateId + "/quote").then().statusCode(400);
        as(desk).body(Map.of("fee", 370, "preparerId", preparerId, "message", "Includes the rental (Schedule E)"))
            .post("/estimates/" + estimateId + "/quote").then().statusCode(200).body("status", equalTo("QUOTED"));

        // 5. They accept: the engagement opens at that price with its letter ready to sign
        int engagementId = as(client).post("/portal/estimates/" + estimateId + "/accept")
            .then().statusCode(200).body("status", equalTo("ACCEPTED")).extract().path("engagementId");
        as(client).get("/portal/engagements").then()
            .body("[0].id", equalTo(engagementId)).body("[0].status", equalTo("LETTER_SENT")).body("[0].quotedFee", equalTo(370.0f));
        as(client).body(Map.of("fullName", "Nora Newcomer")).post("/portal/engagements/" + engagementId + "/sign")
            .then().statusCode(200).body("status", equalTo("SIGNED"));

        // 6. Documents
        List<Integer> documents = as(client).get("/portal/engagements/" + engagementId + "/documents")
            .then().extract().jsonPath().getList("findAll { it.required }.id");
        for (int id : documents) {
            given().auth().oauth2(client).multiPart("file", "doc.pdf", PDF, "application/pdf")
                .post("/portal/documents/" + id + "/file").then().statusCode(200);
            as(preparer).body(Map.of("decision", "ACCEPT")).patch("/documents/" + id + "/review").then().statusCode(200);
        }
        move(preparer, engagementId, "AWAITING_DOCS", 200);

        // 7. Preparation and review; the client can't see the result or sign before the review is done
        move(preparer, engagementId, "IN_PREP", 200);
        as(preparer).body(Map.of("amount", 1840)).patch("/engagements/" + engagementId + "/result").then().statusCode(200);
        as(client).get("/portal/engagements").then().body("[0].resultAmount", nullValue());
        as(client).body(Map.of("fullName", "Nora Newcomer")).post("/portal/engagements/" + engagementId + "/sign-return")
            .then().statusCode(409);
        move(preparer, engagementId, "IN_REVIEW", 200);
        as(reviewer).body(Map.of()).post("/engagements/" + engagementId + "/review/approve").then().statusCode(200);

        // 8. They see the refund and sign the return; only then can it be filed
        as(client).get("/portal/engagements").then()
            .body("[0].resultAmount", equalTo(1840.0f)).body("[0].returnNeedsSignature", equalTo(true));
        move(preparer, engagementId, "FILED", 409);
        as(client).body(Map.of("fullName", "Someone Else")).post("/portal/engagements/" + engagementId + "/sign-return")
            .then().statusCode(409).body("detail", containsString("Nora Newcomer"));
        as(client).body(Map.of("fullName", "nora newcomer")).post("/portal/engagements/" + engagementId + "/sign-return")
            .then().statusCode(200).body("returnNeedsSignature", equalTo(false)).body("returnSignedAt", not(nullValue()));
        as(client).get("/portal/invoices").then().body("$", hasSize(0));
        move(preparer, engagementId, "FILED", 200);

        // 9. Filing sent the bill; a declined card changes nothing, the good one pays it, and it can't be paid twice
        int invoiceId = as(client).get("/portal/invoices").then()
            .body("[0].balance", equalTo(370.0f)).body("[0].engagementId", equalTo(engagementId)).extract().path("[0].id");
        as(client).body(Map.of("card", "VISA_0002")).post("/portal/invoices/" + invoiceId + "/pay").then().statusCode(409);
        as(client).body(Map.of("card", "4111111111111111")).post("/portal/invoices/" + invoiceId + "/pay").then().statusCode(400);
        as(client).body(Map.of("card", "VISA_4242")).post("/portal/invoices/" + invoiceId + "/pay")
            .then().statusCode(200).body("status", equalTo("PAID")).body("balance", equalTo(0.0f))
            .body("paidWith", equalTo("Card ending 4242"));
        as(client).body(Map.of("card", "VISA_4242")).post("/portal/invoices/" + invoiceId + "/pay").then().statusCode(409);

        // 10. The IRS accepts it, and the history shows who did what
        move(preparer, engagementId, "ACCEPTED", 200);
        as(preparer).get("/engagements/" + engagementId + "/history").then()
            .body("find { it.note == 'Return signed electronically by Nora Newcomer' }.changedBy", equalTo(email));
    }

    @Test
    void signUp_refusesAnEmailTheFirmAlreadyHas() {
        // A client file the front desk opened, without portal access: signing up must not open that file
        String email = newEmail();
        as(staff("front_desk")).body(Map.of("clientType", "INDIVIDUAL", "firstName", "Real", "lastName", "Client", "email", email))
            .post("/clients").then().statusCode(201);
        given().contentType(ContentType.JSON).body(account(email)).post("/auth/sign-up")
            .then().statusCode(409).body("detail", containsString("already have this email"));
        given().contentType(ContentType.JSON).body(account("admin@taxprep.test")).post("/auth/sign-up").then().statusCode(409);
    }

    @Test
    void signUp_validatesAndCannotChooseARole() {
        given().contentType(ContentType.JSON).body(Map.of("clientType", "BUSINESS", "firstName", "A", "lastName", "B",
                "email", newEmail(), "password", "short"))
            .post("/auth/sign-up").then().statusCode(400);

        Map<String, Object> sneaky = new java.util.HashMap<>(account(newEmail()));
        sneaky.put("role", "ADMIN");
        String token = given().contentType(ContentType.JSON).body(sneaky).post("/auth/sign-up")
            .then().statusCode(201).extract().path("accessToken");
        as(token).get("/clients").then().statusCode(403);
        as(token).get("/estimates").then().statusCode(403);
    }

    @Test
    void clientsCannotTouchEachOthersEstimatesOrInvoices() {
        String nora = signUp(newEmail());
        String stranger = signUp(newEmail());
        int estimateId = as(nora).body(Map.of("serviceId", serviceId("1040"), "taxYear", taxYear)).post("/portal/estimates")
            .then().statusCode(201).extract().path("id");
        as(stranger).get("/portal/estimates").then().body("$", hasSize(0));
        as(stranger).post("/portal/estimates/" + estimateId + "/accept").then().statusCode(404);
        as(stranger).post("/portal/estimates/" + estimateId + "/decline").then().statusCode(404);

        String desk = staff("front_desk");
        as(desk).body(Map.of("fee", 100)).post("/estimates/" + estimateId + "/quote").then().statusCode(200);
        int engagementId = as(nora).post("/portal/estimates/" + estimateId + "/accept").then().statusCode(200).extract().path("engagementId");
        int invoiceId = as(desk).body(Map.of("engagementId", engagementId)).post("/invoices").then().statusCode(201).extract().path("id");
        as(desk).post("/invoices/" + invoiceId + "/issue").then().statusCode(200);
        as(stranger).body(Map.of("card", "VISA_4242")).post("/portal/invoices/" + invoiceId + "/pay").then().statusCode(404);
        as(stranger).body(Map.of("fullName", "Nora Newcomer")).post("/portal/engagements/" + engagementId + "/sign-return")
            .then().statusCode(404);
    }
}
