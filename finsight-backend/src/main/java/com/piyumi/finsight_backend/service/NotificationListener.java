package com.piyumi.finsight_backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/** Does the slow part of notifications in the background, after the change was saved. */
@Component
public class NotificationListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

    private final BudgetAlertService budgetAlertService;
    private final PushService pushService;
    private final Executor executor;
    private final Set<String> waiting = ConcurrentHashMap.newKeySet();

    public NotificationListener(BudgetAlertService budgetAlertService, PushService pushService,
                                @Qualifier("applicationTaskExecutor") Executor executor) {
        this.budgetAlertService = budgetAlertService;
        this.pushService = pushService;
        this.executor = executor;
    }

    @TransactionalEventListener(fallbackExecution = true)
    public void onSpendingChanged(SpendingChanged event) {
        // An import changes up to 100 transactions at once, but needs only one check
        if (!waiting.add(event.email())) return;
        run(() -> {
            waiting.remove(event.email());
            budgetAlertService.check(event.email());
        });
    }

    @TransactionalEventListener
    public void onCreated(NotificationService.Created n) {
        run(() -> pushService.send(n.userId(), n.title(), n.body(), n.link()));
    }

    private void run(Runnable task) {
        executor.execute(() -> {
            try {
                task.run();
            } catch (RuntimeException e) {
                log.error("Notification failed", e);
            }
        });
    }
}
