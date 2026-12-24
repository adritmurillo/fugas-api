package com.microexpense.tracker;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("csv")
class RestApiIntegrationTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void overrideStorageDir(DynamicPropertyRegistry registry) {
        registry.add("tracker.storage.data-dir", () -> tempDir.resolve("api-data").toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void enforcesJwtSecurityMultiTenantIdorIsolationAndRightToBeForgotten() throws Exception {
        // 1. Unauthenticated access must be rejected with 401
        mockMvc.perform(get("/api/v1/expenses")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/analytics/summary")).andExpect(status().isUnauthorized());

        // 2. Register User A & User B
        String tokenA = registerAndExtractToken("alice@tracker.pe", "SecretPass123!", "Alice Perez");
        String tokenB = registerAndExtractToken("bob@tracker.pe", "SecretPass456!", "Bob Ramos");

        // Duplicate email must fail with 409 Conflict
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@tracker.pe\",\"password\":\"AnotherPass123\",\"fullName\":\"Clone\"}"))
                .andExpect(status().isConflict());

        // Wrong password login must fail with 401 Unauthorized
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@tracker.pe\",\"password\":\"WrongPassword!\"}"))
                .andExpect(status().isUnauthorized());

        // Valid login succeeds with JWT
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@tracker.pe\",\"password\":\"SecretPass123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType", is("Bearer")));

        // 3. User A sets budget (verifies both numeric and exact string decimal payloads from mobile clients), logs income/expense, creates goal, imports Yape CSV
        mockMvc.perform(put("/api/v1/budgets/2026-12")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limitAmountPen\": \"1500.55\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.limitAmountPen", is(1500.55)));

        mockMvc.perform(put("/api/v1/budgets/2026-12")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"limitAmountPen\": 1500.00}"))
                .andExpect(status().isOk());

        MvcResult expenseRes = mockMvc.perform(post("/api/v1/expenses")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "date": "2026-12-06",
                                  "amount": "100.00",
                                  "currency": "USD",
                                  "exchangeRateToPen": "3.75",
                                  "category": "BILLS_SERVICES",
                                  "nature": "FIXED",
                                  "description": "Cloud server"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.baseAmountPen", is(375.00)))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andReturn();
        String aliceExpenseId = extractField(expenseRes, "id");

        MvcResult goalRes = mockMvc.perform(post("/api/v1/goals")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Alice Emergency\",\"targetAmountPen\":\"1000.00\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String aliceGoalId = extractField(goalRes, "id");

        // 4. IDOR / Cross-tenant isolation verification: User B MUST NOT see or touch Alice's data!
        mockMvc.perform(get("/api/v1/expenses").header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/v1/budgets/2026-12").header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/expenses/" + aliceExpenseId).header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/goals/" + aliceGoalId + "/contribute")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amountPen\": \"100.00\"}"))
                .andExpect(status().isBadRequest());

        // 5. Both User A and User B can upload the EXACT same Yape CSV independently without colliding!
        String yapeCsv = """
                Fecha,Tipo,Monto,Descripcion,Nro Operacion
                20/11/2026,Yapeaste,S/ 44.90,NETFLIX.COM *1122,YP-9001
                20/12/2026,Yapeaste,S/ 45.90,Netflix.com *3344,YP-9002
                """;
        MockMultipartFile file = new MockMultipartFile("file", "yape.csv", "text/csv", yapeCsv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/v1/imports/csv").file(file).param("source", "YAPE_IMPORT")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expensesImported", is(2)));

        mockMvc.perform(multipart("/api/v1/imports/csv").file(file).param("source", "YAPE_IMPORT")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expensesImported", is(2)));

        // Subscription detector & Excel export for Alice
        mockMvc.perform(get("/api/v1/subscriptions/detected").header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].merchantKey", is("netflix com")));

        MvcResult exportRes = mockMvc.perform(get("/api/v1/reports/2026-12/export")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("financial-report-2026-12.csv")))
                .andReturn();
        assertTrue(exportRes.getResponse().getContentAsString(StandardCharsets.UTF_8).startsWith("\uFEFF"));

        // 6. Right to be forgotten: Alice deletes her account; Bob's data remains untouched
        mockMvc.perform(delete("/api/v1/auth/account").header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@tracker.pe\",\"password\":\"SecretPass123!\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/expenses").header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void validationErrorsAndOpenApiSpecReturnCleanStructuredResponses() throws Exception {
        String token = registerAndExtractToken("validator@tracker.pe", "ValidPass123!", "Val Tester");

        mockMvc.perform(post("/api/v1/expenses")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": -10.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.amount").exists());

        mockMvc.perform(post("/api/v1/expenses")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 20.00,\"currency\": \"EUR\",\"category\": \"OTHER\",\"nature\": \"MICRO\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("EUR")));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title", containsString("Micro-Expense")));
    }

    @Test
    void offlineSyncPushPullTombstonesAndMobileNotificationIngestionWorkEndToEnd() throws Exception {
        String tokenA = registerAndExtractToken("sync-alice@tracker.pe", "SyncPass123!", "Sync Alice");
        String tokenB = registerAndExtractToken("sync-bob@tracker.pe", "SyncPass456!", "Sync Bob");
        String offlineUuid = "01947c5e-1111-7abc-9def-000000000001";

        // 1. Offline push with client UUID (executed twice to prove idempotency)
        String pushPayload = """
                {
                  "expenses": [
                    {
                      "clientId": "01947c5e-1111-7abc-9def-000000000001",
                      "deleted": false,
                      "date": "2026-12-16",
                      "amount": "11.50",
                      "currency": "PEN",
                      "category": "FOOD_SNACKS",
                      "nature": "MICRO",
                      "description": "Offline bodega coffee"
                    }
                  ],
                  "incomes": [],
                  "goals": []
                }
                """;

        MvcResult push1 = mockMvc.perform(post("/api/v1/sync/push")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pushPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expensesUpserted", is(1)))
                .andReturn();
        String cursorAfterPush = extractField(push1, "serverTimestamp");

        // Replay identical push -> idempotent upsert, still 1 expense
        mockMvc.perform(post("/api/v1/sync/push")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pushPayload))
                .andExpect(status().isOk());

        // Cross-tenant hijack attempt: Bob tries to push Alice's UUID -> MUST fail with 400!
        mockMvc.perform(post("/api/v1/sync/push")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pushPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("another account")));

        // 2. Soft-delete on Device A -> Device B pulls tombstone since cursorAfterPush
        mockMvc.perform(delete("/api/v1/expenses/" + offlineUuid)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/sync/pull")
                        .param("since", cursorAfterPush)
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedExpenseIds[0]", is(offlineUuid)));

        // 3. Real-time Yape notification ingestion + duplicate skip + promo ignore
        String yapeNotif = """
                {
                  "appPackage": "com.bcp.innovacxion.yapeapp",
                  "title": "Yape!",
                  "body": "¡Yapeaste! S/ 16.50 a Tambo Miraflores",
                  "receivedAt": "2026-12-16T19:30:10Z",
                  "notificationId": "android-notif-777"
                }
                """;
        mockMvc.perform(post("/api/v1/imports/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(yapeNotif))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("IMPORTED_EXPENSE")))
                .andExpect(jsonPath("$.baseAmountPen", is(16.50)));

        // Android double-delivery of same notification -> DUPLICATE_SKIPPED
        mockMvc.perform(post("/api/v1/imports/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(yapeNotif))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DUPLICATE_SKIPPED")));

        // Spam/Promo notification -> IGNORED_NON_TRANSACTIONAL
        mockMvc.perform(post("/api/v1/imports/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "appPackage": "com.bcp.innovacxion.yapeapp",
                                  "title": "Yape",
                                  "body": "¡Gana S/ 500 participando en el sorteo Yape!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("IGNORED_NON_TRANSACTIONAL")));
    }

    @Test
    void inboxPendingReviewBatchConfirmAutoLearnsMerchantRuleAndEnforcesTenantIsolation() throws Exception {
        String tokenA = registerAndExtractToken("inbox-a@test.com", "StrongPass123", "Inbox User A");
        String tokenB = registerAndExtractToken("inbox-b@test.com", "StrongPass123", "Inbox User B");

        // 1. Apple Pay / Shortcut drops 2 items into User A's "Por confirmar" Inbox
        MvcResult firstEnqueue = mockMvc.perform(post("/api/v1/inbox")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "entryKind": "EXPENSE",
                                  "amount": "15.00",
                                  "currency": "PEN",
                                  "description": "Elizabeth Caq*",
                                  "sourceChannel": "APPLE_PAY"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expenseCategory", is("OTHER")))
                .andExpect(jsonPath("$.expenseNature", is("REGULAR")))
                .andReturn();
        String pendingId1 = extractField(firstEnqueue, "id");

        MvcResult secondEnqueue = mockMvc.perform(post("/api/v1/inbox")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "entryKind": "EXPENSE",
                                  "amount": "9.90",
                                  "currency": "PEN",
                                  "description": "Compra de prueba",
                                  "sourceChannel": "SHORTCUT"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String pendingId2 = extractField(secondEnqueue, "id");

        // 2. Notification text queued into Inbox (not auto-dumped into expenses!) + duplicate skipped
        String notifBody = """
                {
                  "appPackage": "ios.shortcuts.mail",
                  "title": "BCP",
                  "body": "¡Te yapearon! S/ 45.00 de Jeraldine Mur*",
                  "notificationId": "inbox-mail-001"
                }
                """;
        mockMvc.perform(post("/api/v1/inbox/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(notifBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("QUEUED_PENDING")));

        mockMvc.perform(post("/api/v1/inbox/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(notifBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("DUPLICATE_SKIPPED")));

        // 3. Tenant isolation: User B sees 0 pending items and cannot dismiss User A's item
        mockMvc.perform(get("/api/v1/inbox").header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(delete("/api/v1/inbox/" + pendingId1).header(HttpHeaders.AUTHORIZATION, bearer(tokenB)))
                .andExpect(status().isNotFound());

        // 4. Confirm pendingId1 (overriding to FOOD_SNACKS + MICRO -> auto-learns rule!) and dismiss pendingId2
        mockMvc.perform(post("/api/v1/inbox/confirm-batch")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "itemsToConfirm": [
                                    {
                                      "pendingId": "%s",
                                      "entryKind": "EXPENSE",
                                      "expenseCategory": "FOOD_SNACKS",
                                      "expenseNature": "MICRO",
                                      "description": "Elizabeth Caq*"
                                    }
                                  ],
                                  "idsToDismiss": ["%s"],
                                  "rememberRules": true
                                }
                                """.formatted(pendingId1, pendingId2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedCount", is(1)))
                .andExpect(jsonPath("$.dismissedCount", is(1)))
                .andExpect(jsonPath("$.rulesLearnedCount", is(1)));

        // 5. Verify learned rule exists & automatically categorizes the NEXT "Elizabeth Caq*" arrival!
        mockMvc.perform(get("/api/v1/rules").header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].merchantKey", is("elizabeth caq")))
                .andExpect(jsonPath("$[0].expenseCategory", is("FOOD_SNACKS")))
                .andExpect(jsonPath("$[0].expenseNature", is("MICRO")));

        mockMvc.perform(post("/api/v1/inbox")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "entryKind": "EXPENSE",
                                  "amount": "18.00",
                                  "currency": "PEN",
                                  "description": "Elizabeth Caq*",
                                  "sourceChannel": "APPLE_PAY"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expenseCategory", is("FOOD_SNACKS")))
                .andExpect(jsonPath("$.expenseNature", is("MICRO")));

        // 6. Delete rule works cleanly
        mockMvc.perform(delete("/api/v1/rules/EXPENSE/elizabeth caq")
                        .header(HttpHeaders.AUTHORIZATION, bearer(tokenA)))
                .andExpect(status().isNoContent());
    }

    private String registerAndExtractToken(String email, String password, String fullName) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"password\":\"%s\",\"fullName\":\"%s\"}", email, password, fullName)))
                .andExpect(status().isCreated())
                .andReturn();
        return extractField(result, "accessToken");
    }

    private String extractField(MvcResult result, String field) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        return json.get(field).asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
