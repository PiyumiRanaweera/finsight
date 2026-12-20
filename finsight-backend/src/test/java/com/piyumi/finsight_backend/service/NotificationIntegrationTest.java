package com.piyumi.finsight_backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.piyumi.finsight_backend.IntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.security.interfaces.ECPublicKey;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NotificationIntegrationTest extends IntegrationTestBase {

    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private ReminderJob reminderJob;
    @Autowired
    private Clock clock;
    @MockitoBean
    private PushClient pushClient; // tests never contact a real push service

    private String token;
    private LocalDate today;

    @BeforeEach
    void signUp() {
        token = register();
        today = LocalDate.now(clock);
    }

    // ---------- budget alerts ----------

    @Test
    void budgetAlerts_warnOnceWhenNearlyUsedAndOnceWhenExceeded() {
        call(HttpMethod.PUT, "/api/budgets/overall", Map.of("monthlyLimit", 1000));
        spend(500);
        spend(350);
        await().untilAsserted(() -> assertThat(titles()).containsExactly("Monthly budget: 85% used"));
        spend(50); // still between the two levels
        spend(200);
        await().untilAsserted(() -> assertThat(titles()).containsExactly("Monthly budget exceeded", "Monthly budget: 85% used"));
        spend(10);

        JsonNode latest = get("/api/notifications").get(0);
        assertThat(latest.get("body").asText()).isEqualTo("You've spent LKR 1,100 of LKR 1,000 this month.");
        assertThat(titles()).hasSize(2);
    }

    @Test
    void importedTransactions_alsoTriggerAlerts() {
        call(HttpMethod.PUT, "/api/budgets/overall", Map.of("monthlyLimit", 100));
        call(HttpMethod.POST, "/api/import/confirm", Map.of("rows", Collections.nCopies(30, expense(5))));

        await().untilAsserted(() -> assertThat(titles()).containsExactly("Monthly budget exceeded"));
    }

    // ---------- reminders ----------

    @Test
    void billDueTomorrow_isAnnouncedOnceAtASensibleHour() {
        recurring("Rent", today.plusDays(1));
        recurring("Gym", today.plusDays(2));

        reminderJob.remind(today.atTime(2, 0));
        assertThat(titles()).isEmpty();

        reminderJob.remind(today.atTime(9, 5));
        reminderJob.remind(today.atTime(9, 15));
        assertThat(titles()).containsExactly("Rent is due tomorrow");
    }

    @Test
    void dailyReminder_isOptInAndSkippedOnceSomethingWasRecorded() {
        reminderJob.remind(today.atTime(20, 0));
        assertThat(titles()).isEmpty();

        settings(true, true, true);
        reminderJob.remind(today.atTime(20, 0));
        assertThat(titles()).containsExactly("Anything to add today?");

        token = register();
        settings(true, true, true);
        spend(5);
        reminderJob.remind(today.atTime(20, 0));
        assertThat(titles()).isEmpty();
    }

    @Test
    void turnedOffTypes_areNotCreated() {
        settings(false, false, false);
        recurring("Rent", today.plusDays(1));
        reminderJob.remind(today.atTime(10, 0));
        assertThat(titles()).isEmpty();
    }

    // ---------- inbox ----------

    @Test
    void inbox_isPrivateAndCanBeMarkedRead() {
        recurring("Rent", today.plusDays(1));
        reminderJob.remind(today.atTime(10, 0));
        assertThat(get("/api/notifications/unread").get("count").asInt()).isEqualTo(1);

        String owner = token;
        token = register();
        assertThat(titles()).isEmpty();
        call(HttpMethod.POST, "/api/notifications/read", null);
        token = owner;
        assertThat(get("/api/notifications/unread").get("count").asInt()).isEqualTo(1);

        call(HttpMethod.POST, "/api/notifications/read", null);
        assertThat(get("/api/notifications/unread").get("count").asInt()).isZero();
    }

    // ---------- push ----------

    @Test
    void push_reachesTheDeviceUntilTheBrowserSaysItIsGone() throws Exception {
        String endpoint = endpoint();
        assertThat(subscribe(endpoint)).isEqualTo(HttpStatus.NO_CONTENT);
        when(pushClient.send(eq(endpoint), anyString(), any())).thenReturn(410);

        remindAbout("Rent");
        String key = get("/api/notifications/push-key").get("publicKey").asText();
        verify(pushClient, timeout(5000)).send(eq(endpoint), endsWith(", k=" + key), any());

        // 410 means unsubscribed, so later messages skip it (a second device shows when they were sent)
        String other = endpoint();
        subscribe(other);
        await().untilAsserted(() -> {
            remindAbout("Bill " + UUID.randomUUID());
            verify(pushClient, atLeastOnce()).send(eq(other), anyString(), any());
        });
        clearInvocations(pushClient);
        remindAbout("Internet");
        verify(pushClient, timeout(5000)).send(eq(other), anyString(), any());
        verify(pushClient, never()).send(eq(endpoint), anyString(), any());
    }

    @Test
    void sharedBrowser_onlyGetsMessagesForWhoeverSignedInLast() throws Exception {
        String endpoint = endpoint();
        subscribe(endpoint);
        String first = token;
        token = register();
        subscribe(endpoint);
        String own = endpoint();
        token = first;
        subscribe(own);

        remindAbout("Rent");

        verify(pushClient, timeout(5000)).send(eq(own), anyString(), any());
        verify(pushClient, never()).send(eq(endpoint), anyString(), any());
    }

    @Test
    void changingThePassword_disconnectsOtherDevices() throws Exception {
        String old = endpoint();
        subscribe(old);
        token = call(HttpMethod.POST, "/api/me/change-password",
                Map.of("currentPassword", "password123", "newPassword", "different456")).getBody().get("token").asText();
        String current = endpoint();
        subscribe(current);

        remindAbout("Rent");

        verify(pushClient, timeout(5000)).send(eq(current), anyString(), any());
        verify(pushClient, never()).send(eq(old), anyString(), any());
    }

    @Test
    void subscribe_refusesAddressesThatAreNotPushServices() throws Exception {
        assertThat(subscribe("https://169.254.169.254/latest")).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(call(HttpMethod.PUT, "/api/notifications/push", Map.of("endpoint", endpoint(),
                "keys", Map.of("p256dh", "AAAA", "auth", "AAAA"))).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    // ---------- helpers ----------

    private void remindAbout(String name) {
        recurring(name, today.plusDays(1));
        reminderJob.remind(today.atTime(10, 0));
    }

    private static String endpoint() {
        return "https://fcm.googleapis.com/fcm/send/" + UUID.randomUUID();
    }

    private HttpStatusCode subscribe(String endpoint) throws Exception {
        var encoder = Base64.getUrlEncoder().withoutPadding();
        String key = encoder.encodeToString(WebPush.encode((ECPublicKey) WebPush.newKeyPair().getPublic()));
        return call(HttpMethod.PUT, "/api/notifications/push", Map.of("endpoint", endpoint,
                "keys", Map.of("p256dh", key, "auth", encoder.encodeToString(new byte[16])))).getStatusCode();
    }

    private void settings(boolean bills, boolean budgets, boolean daily) {
        assertThat(call(HttpMethod.PUT, "/api/notifications/settings",
                Map.of("bills", bills, "budgets", budgets, "daily", daily)).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    private void recurring(String name, LocalDate next) {
        assertThat(call(HttpMethod.POST, "/api/recurring", Map.of("type", "EXPENSE", "amount", 50, "description", name,
                "frequency", "MONTHLY", "nextDate", next.toString())).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    private Map<String, Object> expense(int amount) {
        return Map.of("type", "EXPENSE", "amount", amount, "description", "Test", "transactionDate", today.toString());
    }

    private void spend(int amount) {
        assertThat(call(HttpMethod.POST, "/api/transactions", expense(amount)).getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    private List<String> titles() {
        return get("/api/notifications").findValuesAsText("title");
    }

    private String register() {
        return rest.postForObject("/api/auth/register", Map.of("email", UUID.randomUUID() + "@test.com",
                "password", "password123", "fullName", "Tester"), JsonNode.class).get("token").asText();
    }

    private JsonNode get(String path) {
        ResponseEntity<JsonNode> response = call(HttpMethod.GET, path, null);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody();
    }

    private ResponseEntity<JsonNode> call(HttpMethod method, String path, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return rest.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
    }
}
