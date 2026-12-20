package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.dto.NotificationResponse;
import com.piyumi.finsight_backend.dto.NotificationSettings;
import com.piyumi.finsight_backend.entity.Notification;
import com.piyumi.finsight_backend.entity.User;
import com.piyumi.finsight_backend.repository.NotificationRepository;
import com.piyumi.finsight_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Messages are kept in the app, and also pushed to the devices that allow it. */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher events;

    public record Created(Long userId, String title, String body, String link) {}

    public List<NotificationResponse> getAll(String email) {
        return notificationRepository.findTop50ByUserEmailOrderByCreatedAtDescIdDesc(email).stream()
                .map(n -> new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getLink(),
                        n.isRead(), n.getCreatedAt()))
                .toList();
    }

    public long countUnread(String email) {
        return notificationRepository.countByUserEmailAndReadFalse(email);
    }

    @Transactional
    public void markAllRead(String email) {
        notificationRepository.markAllRead(email);
    }

    /** key says what the message is about: the same key is only ever sent once to a user. */
    @Transactional
    public void notify(User user, Notification.Type type, String key, String title, String body, String link) {
        boolean wanted = switch (type) {
            case BILL -> user.isNotifyBills();
            case BUDGET -> user.isNotifyBudgets();
            case DAILY -> user.isNotifyDaily();
        };
        if (!wanted) return;
        int added = notificationRepository.insertIfNew(user.getId(), type.name(), key, title, body, link, Instant.now());
        if (added == 1) events.publishEvent(new Created(user.getId(), title, body, link));
    }

    public NotificationSettings getSettings(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        return new NotificationSettings(user.isNotifyBills(), user.isNotifyBudgets(), user.isNotifyDaily());
    }

    @Transactional
    public void updateSettings(String email, NotificationSettings settings) {
        User user = userRepository.findByEmail(email).orElseThrow();
        user.setNotifyBills(settings.bills());
        user.setNotifyBudgets(settings.budgets());
        user.setNotifyDaily(settings.daily());
    }

    @Transactional
    public void deleteOld() {
        notificationRepository.deleteOlderThan(Instant.now().minus(Duration.ofDays(90)));
    }
}
