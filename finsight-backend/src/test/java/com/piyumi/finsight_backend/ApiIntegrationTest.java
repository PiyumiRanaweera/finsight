package com.piyumi.finsight_backend;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Each test registers its own user, so tests don't affect each other. */
class ApiIntegrationTest extends IntegrationTestBase {

    @Autowired
    private TestRestTemplate rest;

    private String email;
    private JsonNode session;

    @BeforeEach
    void signUp() {
        email = UUID.randomUUID() + "@test.com";
        session = register(email);
    }

    // ---------- sessions ----------

    @Test
    void logout_endsTheSessionEvenWithoutAnAccessToken() {
        String refreshToken = session.get("refreshToken").asText();

        assertThat(call(HttpMethod.POST, "/api/auth/logout", null, Map.of("refreshToken", refreshToken))
                .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(refresh(refreshToken).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void refreshToken_worksOnlyOnce() {
        String first = session.get("refreshToken").asText();

        ResponseEntity<JsonNode> rotated = refresh(first);
        assertThat(rotated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(refresh(first).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refresh(rotated.getBody().get("refreshToken").asText()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void changePassword_signsOutOtherDevicesButKeepsThisOne() {
        String otherDevice = call(HttpMethod.POST, "/api/auth/login", null,
                Map.of("email", email, "password", "password123")).getBody().get("refreshToken").asText();

        ResponseEntity<JsonNode> changed = call(HttpMethod.POST, "/api/me/change-password", token(),
                Map.of("currentPassword", "password123", "newPassword", "different456"));

        assertThat(changed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(refresh(otherDevice).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(refresh(changed.getBody().get("refreshToken").asText()).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void changePassword_withWrongCurrentPasswordIsABadRequest() {
        assertThat(call(HttpMethod.POST, "/api/me/change-password", token(),
                Map.of("currentPassword", "not-it-at-all", "newPassword", "different456")).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // ---------- categories ----------

    @Test
    void newAccount_startsWithCategories() {
        assertThat(get("/api/categories")).isNotEmpty();
    }

    @Test
    void deletingACategoryInUse_keepsItsTransactions() {
        long categoryId = call(HttpMethod.POST, "/api/categories", token(), Map.of("name", "Pets"))
                .getBody().get("id").asLong();
        add("EXPENSE", "100.00", "2026-03-10", "Cat food", categoryId);
        call(HttpMethod.PUT, "/api/budgets", token(), Map.of("categoryId", categoryId, "monthlyLimit", 500));
        assertThat(get("/api/budgets")).hasSize(1);

        assertThat(call(HttpMethod.DELETE, "/api/categories/" + categoryId, token(), null).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);

        JsonNode transactions = get("/api/transactions");
        assertThat(transactions).hasSize(1);
        assertThat(transactions.get(0).get("categoryId").isNull()).isTrue();
        assertThat(get("/api/budgets")).isEmpty();
    }

    @Test
    void usersCannotTouchEachOthersData() {
        long id = add("EXPENSE", "100.00", "2026-03-10", "Private", null);
        String stranger = register(UUID.randomUUID() + "@test.com").get("token").asText();

        assertThat(call(HttpMethod.DELETE, "/api/transactions/" + id, stranger, null).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.GET, "/api/transactions", stranger, null).getBody()).isEmpty();
        assertThat(get("/api/transactions")).hasSize(1);
    }

    // ---------- balances ----------

    @Test
    void summaryAndDailyBalances_carryThePreviousMonthsForward() {
        add("INCOME", "1000.00", "2026-01-31", "January pay", null);
        add("EXPENSE", "250.50", "2026-02-10", "Shoes", null);
        add("INCOME", "50.00", "2026-02-10", "Refund", null);
        add("EXPENSE", "999.00", "2026-03-01", "Next month", null);

        JsonNode summary = get("/api/transactions/summary?year=2026&month=2");
        assertThat(summary.get("openingBalance").decimalValue()).isEqualByComparingTo("1000");
        assertThat(summary.get("income").decimalValue()).isEqualByComparingTo("50");
        assertThat(summary.get("expenses").decimalValue()).isEqualByComparingTo("250.50");
        assertThat(summary.get("closingBalance").decimalValue()).isEqualByComparingTo("799.50");
        assertThat(summary.get("byCategory").get("Uncategorized").decimalValue()).isEqualByComparingTo("250.50");

        JsonNode daily = get("/api/transactions/daily-balances?year=2026&month=2");
        assertThat(daily).hasSize(28);
        assertThat(daily.get(8).get("balance").decimalValue()).isEqualByComparingTo("1000");
        assertThat(daily.get(27).get("balance").decimalValue()).isEqualByComparingTo("799.50");
    }

    @Test
    void summaryForAnEmptyAccountIsZero() {
        assertThat(get("/api/transactions/summary?year=2026&month=2").get("closingBalance").decimalValue())
                .isEqualByComparingTo("0");
        assertThat(get("/api/transactions/trend")).hasSize(6);
    }

    // ---------- CSV import ----------

    @Test
    void import_flagsTransactionsThatAlreadyExist() {
        add("EXPENSE", "450.00", "2026-03-10", "Keells", null);

        JsonNode preview = call(HttpMethod.POST, "/api/import/preview", token(), Map.of("csv",
                "Date,Description,Amount\n2026-03-10,Keells,-450.00\n2026-03-11,Uber,-300.00\n")).getBody();

        assertThat(preview.get("rows").get(0).get("duplicate").asBoolean()).isTrue();
        assertThat(preview.get("rows").get(1).get("duplicate").asBoolean()).isFalse();
    }

    @Test
    void import_savesNothingWhenOneRowIsInvalid() {
        Map<String, Object> good = Map.of("amount", 10, "type", "EXPENSE",
                "description", "Good", "transactionDate", "2026-03-10");
        Map<String, Object> foreignCategory = Map.of("amount", 10, "type", "EXPENSE",
                "description", "Bad", "transactionDate", "2026-03-10", "categoryId", 999999);

        assertThat(call(HttpMethod.POST, "/api/import/confirm", token(),
                Map.of("rows", List.of(good, foreignCategory))).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(get("/api/transactions")).isEmpty();

        assertThat(call(HttpMethod.POST, "/api/import/confirm", token(),
                Map.of("rows", List.of(good))).getBody().get("imported").asInt()).isEqualTo(1);
    }

    // ---------- errors ----------

    @Test
    void badInputIsTheCallersErrorNotAServerError() {
        assertThat(call(HttpMethod.GET, "/api/transactions/summary?year=2026&month=13", token(), null)
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(call(HttpMethod.GET, "/api/nope", token(), null).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(call(HttpMethod.POST, "/api/transactions", token(), Map.of("amount", "99999999999999",
                "type", "EXPENSE", "description", "Too big", "transactionDate", "2026-03-10")).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aiWithoutAnApiKeyIsUnavailable() {
        assertThat(call(HttpMethod.POST, "/api/ai/chat", token(), Map.of("question", "Hi")).getStatusCode())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    // ---------- helpers ----------

    private String token() {
        return session.get("token").asText();
    }

    private JsonNode register(String address) {
        return call(HttpMethod.POST, "/api/auth/register", null,
                Map.of("email", address, "password", "password123", "fullName", "Tester")).getBody();
    }

    private ResponseEntity<JsonNode> refresh(String refreshToken) {
        return call(HttpMethod.POST, "/api/auth/refresh", null, Map.of("refreshToken", refreshToken));
    }

    private JsonNode get(String path) {
        ResponseEntity<JsonNode> response = call(HttpMethod.GET, path, token(), null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody();
    }

    private long add(String type, String amount, String date, String description, Long categoryId) {
        var body = new java.util.HashMap<String, Object>(Map.of(
                "type", type, "amount", amount, "transactionDate", date, "description", description));
        body.put("categoryId", categoryId);
        ResponseEntity<JsonNode> response = call(HttpMethod.POST, "/api/transactions", token(), body);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().get("id").asLong();
    }

    private ResponseEntity<JsonNode> call(HttpMethod method, String path, String token, Object body) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) headers.setBearerAuth(token);
        return rest.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
    }
}
