package com.piyumi.finsight_backend.controller;

import com.piyumi.finsight_backend.dto.NotificationResponse;
import com.piyumi.finsight_backend.dto.NotificationSettings;
import com.piyumi.finsight_backend.dto.PushSubscriptionRequest;
import com.piyumi.finsight_backend.service.NotificationService;
import com.piyumi.finsight_backend.service.PushService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final PushService pushService;

    @GetMapping
    public List<NotificationResponse> getAll(Authentication auth) {
        return notificationService.getAll(auth.getName());
    }

    @GetMapping("/unread")
    public Map<String, Long> unread(Authentication auth) {
        return Map.of("count", notificationService.countUnread(auth.getName()));
    }

    @PostMapping("/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(Authentication auth) {
        notificationService.markAllRead(auth.getName());
    }

    @GetMapping("/settings")
    public NotificationSettings getSettings(Authentication auth) {
        return notificationService.getSettings(auth.getName());
    }

    @PutMapping("/settings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateSettings(Authentication auth, @Valid @RequestBody NotificationSettings settings) {
        notificationService.updateSettings(auth.getName(), settings);
    }

    /** What a browser needs to subscribe. */
    @GetMapping("/push-key")
    public Map<String, String> pushKey() {
        return Map.of("publicKey", pushService.publicKey());
    }

    @PutMapping("/push")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void subscribe(Authentication auth, @Valid @RequestBody PushSubscriptionRequest request) {
        pushService.subscribe(auth.getName(), request);
    }

    @DeleteMapping("/push")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribe(Authentication auth, @RequestParam String endpoint) {
        pushService.unsubscribe(auth.getName(), endpoint);
    }
}
