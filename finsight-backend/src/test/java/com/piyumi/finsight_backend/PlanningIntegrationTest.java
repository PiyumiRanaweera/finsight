package com.piyumi.finsight_backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.piyumi.finsight_backend.service.RecurringTransactionJob;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Accounts, transfers, recurring transactions, the overall budget and category totals. */
class PlanningIntegrationTest extends IntegrationTestBase {

    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private Clock clock;
    @Autowired
    private RecurringTransactionJob job;

    private String token;
    private LocalDate today;

    @BeforeEach
    void signUp() {
        token = register();
        today = LocalDate.now(clock);
    }

    // ---------- accounts and transfers ----------

    @Test
    void accountBalance_combinesOpeningBalanceTransactionsAndTransfers() {
        long bank = account("Bank", "BANK", "1000");
        long card = account("Card", "CREDIT_CARD", "-300");
        transaction("INCOME", "500", today, bank);
        transaction("EXPENSE", "50.25", today, card);
        transaction("EXPENSE", "999", today, null);              // belongs to no account
        transaction("EXPENSE", "777", today.plusDays(1), bank);  // hasn't happened yet
        transfer(bank, card, "200");

        assertThat(balance("Bank")).isEqualByComparingTo("1300");
        assertThat(balance("Card")).isEqualByComparingTo("-150.25");
    }

    @Test
    void transfersAreNeitherIncomeNorExpenses() {
        transfer(account("A", "BANK", "100"), account("B", "CASH", "0"), "40");

        JsonNode summary = get("/api/transactions/summary?year=" + today.getYear() + "&month=" + today.getMonthValue());
        assertThat(summary.get("income").decimalValue()).isEqualByComparingTo("0");
        assertThat(summary.get("expenses").decimalValue()).isEqualByComparingTo("0");
    }

    @Test
    void deletingAnAccount_keepsTransactionsAndTheOtherAccountsBalance() {
        long a = account("A", "BANK", "100");
        long b = account("B", "CASH", "0");
        transaction("EXPENSE", "10", today, a);
        transfer(a, b, "40");

        assertThat(status(HttpMethod.DELETE, "/api/accounts/" + a, null)).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(balance("B")).isEqualByComparingTo("40");
        assertThat(get("/api/transactions").get(0).get("accountId").isNull()).isTrue();
        assertThat(get("/api/transfers").get(0).get("fromAccountId").isNull()).isTrue();

        // With neither account left, the transfer has nothing to say
        assertThat(status(HttpMethod.DELETE, "/api/accounts/" + b, null)).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(get("/api/transfers")).isEmpty();
    }

    @Test
    void transfer_needsTwoDifferentAccountsOfYourOwn() {
        long mine = account("Mine", "BANK", "0");
        String me = token;
        token = register();
        long theirs = account("Theirs", "BANK", "0");
        token = me;

        for (Long to : new Long[]{mine, theirs, null}) {
            assertThat(status(HttpMethod.POST, "/api/transfers", transferBody(mine, to, "5")))
                    .isEqualTo(HttpStatus.BAD_REQUEST);
        }
        assertThat(status(HttpMethod.PUT, "/api/accounts/" + theirs,
                Map.of("name", "Stolen", "type", "BANK", "openingBalance", 0))).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(status(HttpMethod.POST, "/api/accounts",
                Map.of("name", "Mine", "type", "CASH", "openingBalance", 0))).isEqualTo(HttpStatus.CONFLICT);
    }

    // ---------- recurring ----------

    @Test
    void recurringStartingToday_isAddedOnceWithItsDetails() {
        long bank = account("Bank", "BANK", "100");
        Map<String, Object> body = recurring("MONTHLY", today, null);
        body.put("accountId", bank);
        JsonNode created = call(HttpMethod.POST, "/api/recurring", body).getBody();
        job.addDueTransactions();

        assertThat(created.get("nextDate").asText()).isEqualTo(today.plusMonths(1).toString());
        JsonNode transactions = get("/api/transactions");
        assertThat(transactions).hasSize(1);
        assertThat(transactions.get(0).get("description").asText()).isEqualTo("Netflix");
        assertThat(balance("Bank")).isEqualByComparingTo("85");
    }

    @Test
    void recurring_catchesUpAfterDowntimeAndStopsAtItsEnd() {
        long id = createRecurring("WEEKLY", today.plusDays(1), 3);
        reschedule(id, today.minusWeeks(5));

        job.addDueTransactions();
        job.addDueTransactions();

        assertThat(dates()).containsExactly(today.minusWeeks(3).toString(),
                today.minusWeeks(4).toString(), today.minusWeeks(5).toString());
        assertThat(get("/api/recurring").get(0).get("remaining").asInt()).isZero();
    }

    @Test
    void recurring_addsEachDateOnceWhenRunsOverlap() {
        long id = createRecurring("DAILY", today.plusDays(1), null);
        reschedule(id, today.minusDays(4));

        IntStream.range(0, 6).parallel().forEach(i -> job.addDueTransactions());

        assertThat(dates()).hasSize(5).doesNotHaveDuplicates();
    }

    @Test
    void recurringOnThe31st_returnsToThe31stAfterAShorterMonth() {
        long id = createRecurring("MONTHLY", today.plusDays(1), 3);
        reschedule(id, LocalDate.of(2025, 1, 31));

        job.addDueTransactions();

        assertThat(dates()).containsExactly("2025-03-31", "2025-02-28", "2025-01-31");
    }

    @Test
    void pausedRecurring_skipsTheDatesItMissed() {
        long id = createRecurring("WEEKLY", today.plusDays(1), null);
        assertThat(status(HttpMethod.POST, "/api/recurring/" + id + "/pause", null)).isEqualTo(HttpStatus.OK);
        reschedule(id, today.minusDays(10));
        job.addDueTransactions();

        JsonNode resumed = call(HttpMethod.POST, "/api/recurring/" + id + "/resume", null).getBody();

        assertThat(get("/api/transactions")).isEmpty();
        assertThat(resumed.get("nextDate").asText()).isEqualTo(today.plusDays(4).toString());
    }

    @Test
    void editingRecurring_keepsTheScheduleUnlessTheDateChanges() {
        long id = createRecurring("MONTHLY", today.plusDays(5), null);
        Map<String, Object> change = recurring("MONTHLY", null, 2);
        change.put("amount", 20);

        JsonNode edited = call(HttpMethod.PUT, "/api/recurring/" + id, change).getBody();
        assertThat(edited.get("nextDate").asText()).isEqualTo(today.plusDays(5).toString());
        assertThat(edited.get("amount").decimalValue()).isEqualByComparingTo("20");

        assertThat(status(HttpMethod.PUT, "/api/recurring/" + id, recurring("MONTHLY", today.minusDays(1), null)))
                .isEqualTo(HttpStatus.BAD_REQUEST);
        token = register();
        assertThat(status(HttpMethod.PUT, "/api/recurring/" + id, change)).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(status(HttpMethod.DELETE, "/api/recurring/" + id, null)).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void deletingACategory_keepsItsRecurringTransaction() {
        long category = call(HttpMethod.POST, "/api/categories", Map.of("name", "Streaming", "icon", "film")).getBody().get("id").asLong();
        Map<String, Object> body = recurring("MONTHLY", today.plusDays(1), null);
        body.put("categoryId", category);
        call(HttpMethod.POST, "/api/recurring", body);
        assertThat(get("/api/recurring").get(0).get("categoryIcon").asText()).isEqualTo("film");

        assertThat(status(HttpMethod.DELETE, "/api/categories/" + category, null)).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(get("/api/recurring").get(0).get("categoryId").isNull()).isTrue();
    }

    // ---------- overall budget, category totals ----------

    @Test
    void overallBudget_coversAllSpendingAndCountsRentOnce() {
        assertThat(get("/api/budgets/overall").has("monthlyLimit")).isFalse();
        assertThat(status(HttpMethod.PUT, "/api/budgets/overall", Map.of("monthlyLimit", 1000))).isEqualTo(HttpStatus.NO_CONTENT);
        transaction("EXPENSE", "400", today.withDayOfMonth(1), null);
        transaction("INCOME", "5000", today.withDayOfMonth(1), null);

        JsonNode overall = get("/api/budgets/overall");
        assertThat(overall.get("spent").decimalValue()).isEqualByComparingTo("400");
        assertThat(overall.get("projected").decimalValue()).isEqualByComparingTo("400");
        assertThat(overall.get("percentUsed").asInt()).isEqualTo(40);
        assertThat(overall.get("status").asText()).isEqualTo("ON_TRACK");

        assertThat(status(HttpMethod.DELETE, "/api/budgets/overall", null)).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(get("/api/budgets/overall").has("monthlyLimit")).isFalse();
    }

    @Test
    void categoryTotals_areForAMonthOrAYearLargestFirst() {
        transaction("EXPENSE", "10", LocalDate.of(2025, 2, 1), null);
        transaction("EXPENSE", "30", LocalDate.of(2025, 12, 31), null);
        transaction("INCOME", "99", LocalDate.of(2025, 2, 1), null);
        long food = 0;
        for (JsonNode c : get("/api/categories")) if (c.get("name").asText().equals("Food")) food = c.get("id").asLong();
        call(HttpMethod.POST, "/api/transactions", Map.of("type", "EXPENSE", "amount", 70, "description", "Lunch",
                "transactionDate", "2025-02-02", "categoryId", food));

        JsonNode year = get("/api/transactions/by-category?type=EXPENSE&year=2025");
        assertThat(year.get(0).get("category").asText()).isEqualTo("Food");
        assertThat(year.get(1).get("total").decimalValue()).isEqualByComparingTo("40");
        assertThat(get("/api/transactions/by-category?type=EXPENSE&year=2025&month=2").get(1).get("total").decimalValue())
                .isEqualByComparingTo("10");
        assertThat(get("/api/transactions/by-category?type=INCOME&year=2025")).hasSize(1);
    }

    @Test
    void newAccount_hasExpenseAndIncomeCategories() {
        assertThat(get("/api/categories").findValuesAsText("type")).contains("EXPENSE", "INCOME");
    }

    // ---------- helpers ----------

    private String register() {
        return rest.postForObject("/api/auth/register", Map.of("email", UUID.randomUUID() + "@test.com",
                "password", "password123", "fullName", "Tester"), JsonNode.class).get("token").asText();
    }

    private long account(String name, String type, String opening) {
        assertThat(status(HttpMethod.POST, "/api/accounts", Map.of("name", name, "type", type, "openingBalance", opening)))
                .isEqualTo(HttpStatus.CREATED);
        return findAccount(name).get("id").asLong();
    }

    private BigDecimal balance(String name) {
        return findAccount(name).get("balance").decimalValue();
    }

    private JsonNode findAccount(String name) {
        for (JsonNode a : get("/api/accounts")) if (a.get("name").asText().equals(name)) return a;
        throw new AssertionError("No account " + name);
    }

    private void transaction(String type, String amount, LocalDate date, Long accountId) {
        Map<String, Object> body = new HashMap<>(Map.of("type", type, "amount", amount,
                "transactionDate", date.toString(), "description", "Test"));
        body.put("accountId", accountId);
        assertThat(status(HttpMethod.POST, "/api/transactions", body)).isEqualTo(HttpStatus.CREATED);
    }

    private Map<String, Object> transferBody(Long from, Long to, String amount) {
        Map<String, Object> body = new HashMap<>(Map.of("amount", amount, "transferDate", today.toString()));
        body.put("fromAccountId", from);
        body.put("toAccountId", to);
        return body;
    }

    private void transfer(Long from, Long to, String amount) {
        assertThat(status(HttpMethod.POST, "/api/transfers", transferBody(from, to, amount))).isEqualTo(HttpStatus.CREATED);
    }

    private Map<String, Object> recurring(String frequency, LocalDate next, Integer remaining) {
        Map<String, Object> body = new HashMap<>(Map.of("type", "EXPENSE", "amount", 15,
                "description", "Netflix", "frequency", frequency));
        body.put("nextDate", next == null ? null : next.toString());
        body.put("remaining", remaining);
        return body;
    }

    private long createRecurring(String frequency, LocalDate next, Integer remaining) {
        return call(HttpMethod.POST, "/api/recurring", recurring(frequency, next, remaining)).getBody().get("id").asLong();
    }

    /** The API refuses past dates, so this stands in for time passing. */
    private void reschedule(long id, LocalDate date) {
        jdbc.update("update recurring_transactions set start_date = ?, next_date = ?, periods_passed = 0 where id = ?", date, date, id);
    }

    private List<String> dates() {
        return get("/api/transactions").findValuesAsText("transactionDate");
    }

    private JsonNode get(String path) {
        ResponseEntity<JsonNode> response = call(HttpMethod.GET, path, null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody();
    }

    private HttpStatusCode status(HttpMethod method, String path, Object body) {
        return call(method, path, body).getStatusCode();
    }

    private ResponseEntity<JsonNode> call(HttpMethod method, String path, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return rest.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
    }
}
