package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.entity.Notification;
import com.piyumi.finsight_backend.entity.RecurringTransaction;
import com.piyumi.finsight_backend.entity.Transaction;
import com.piyumi.finsight_backend.entity.User;
import com.piyumi.finsight_backend.repository.RecurringTransactionRepository;
import com.piyumi.finsight_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/** Runs often, but only speaks up at sensible hours. Each reminder has a key, so it is sent once. */
@Component
@RequiredArgsConstructor
public class ReminderJob {

    private final RecurringTransactionRepository recurringRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${app.recurring.interval-minutes}", timeUnit = TimeUnit.MINUTES)
    public void run() {
        remind(LocalDateTime.now(clock));
        notificationService.deleteOld();
    }

    void remind(LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        int hour = now.getHour();
        if (hour >= 9 && hour < 21) {
            recurringRepository.findActiveOn(today.plusDays(1)).forEach(this::dueTomorrow);
        }
        if (hour >= 20 && hour < 22) {
            for (User user : userRepository.findWithoutEntriesOn(today)) {
                notificationService.notify(user, Notification.Type.DAILY, "daily:" + today,
                        "Anything to add today?", "You haven't recorded anything yet. It only takes a moment.", "/?add=1");
            }
        }
    }

    private void dueTomorrow(RecurringTransaction r) {
        boolean income = r.getType() == Transaction.Type.INCOME;
        notificationService.notify(r.getUser(), Notification.Type.BILL,
                "recurring:" + r.getId() + ":" + r.getNextDate(),
                r.getDescription() + (income ? " is expected tomorrow" : " is due tomorrow"),
                "%s will be added to your %s.".formatted(BudgetAlertService.money(r.getAmount()), income ? "income" : "expenses"),
                "/recurring");
    }
}
