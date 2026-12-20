package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.entity.Notification;
import com.piyumi.finsight_backend.entity.User;
import com.piyumi.finsight_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.YearMonth;
import java.util.Locale;
import java.util.Map;

/** Warns once a month per budget when it is nearly used, and once when it is exceeded. */
@Service
@RequiredArgsConstructor
public class BudgetAlertService {

    private static final int WARN_PERCENT = 80;

    private final BudgetService budgetService;
    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final Clock clock;

    public void check(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        if (!user.isNotifyBudgets()) return;
        Map<String, Object> overall = budgetService.getOverall(email);
        if (overall.containsKey("monthlyLimit")) check(user, "all", "Monthly", overall);
        for (Map<String, Object> budget : budgetService.getAllWithProgress(email)) {
            check(user, String.valueOf(budget.get("id")), (String) budget.get("categoryName"), budget);
        }
    }

    private void check(User user, String id, String name, Map<String, Object> budget) {
        BigDecimal spent = (BigDecimal) budget.get("spent");
        BigDecimal limit = (BigDecimal) budget.get("monthlyLimit");
        int percent = (int) budget.get("percentUsed");
        boolean over = spent.compareTo(limit) > 0;
        if (!over && percent < WARN_PERCENT) return;

        notificationService.notify(user, Notification.Type.BUDGET,
                "budget:%s:%s:%s".formatted(id, YearMonth.now(clock), over ? "over" : "near"),
                over ? name + " budget exceeded" : "%s budget: %d%% used".formatted(name, percent),
                "You've spent %s of %s this month.".formatted(money(spent), money(limit)),
                "/budgets");
    }

    static String money(BigDecimal amount) {
        return "LKR " + new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.ENGLISH)).format(amount);
    }
}
