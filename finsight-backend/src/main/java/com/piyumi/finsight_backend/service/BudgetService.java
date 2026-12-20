package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.dto.BudgetRequest;
import java.time.Clock;
import org.springframework.transaction.annotation.Transactional;
import com.piyumi.finsight_backend.entity.Budget;
import com.piyumi.finsight_backend.entity.Category;
import com.piyumi.finsight_backend.entity.Transaction;
import com.piyumi.finsight_backend.entity.User;
import com.piyumi.finsight_backend.repository.BudgetRepository;
import com.piyumi.finsight_backend.repository.CategoryRepository;
import com.piyumi.finsight_backend.repository.TransactionRepository;
import com.piyumi.finsight_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    // Early in the month a few purchases say little about the pace, so assume at least a week has passed
    private static final int MIN_DAYS_FOR_PACE = 7;

    public List<Map<String, Object>> getAllWithProgress(String email) {
        YearMonth now = YearMonth.now(clock);
        int dayOfMonth = LocalDate.now(clock).getDayOfMonth();
        int daysInMonth = now.lengthOfMonth();

        List<Transaction> monthTxs = transactionRepository
                .findByUserEmailAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(
                        email, now.atDay(1), now.atEndOfMonth());

        List<Map<String, Object>> result = new ArrayList<>();

        for (Budget b : budgetRepository.findByUserEmail(email)) {
            List<BigDecimal> amounts = monthTxs.stream()
                    .filter(t -> t.getType() == Transaction.Type.EXPENSE)
                    .filter(t -> t.getCategory() != null
                            && t.getCategory().getId().equals(b.getCategory().getId()))
                    .map(Transaction::getAmount)
                    .toList();
            BigDecimal spent = amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal projected = project(amounts, b.getMonthlyLimit(), dayOfMonth, daysInMonth);

            Map<String, Object> item = progress(b.getMonthlyLimit(), spent, projected);
            item.put("id", b.getId());
            item.put("categoryId", b.getCategory().getId());
            item.put("categoryName", b.getCategory().getName());
            item.put("categoryIcon", b.getCategory().getIcon());
            result.add(item);
        }
        return result;
    }

    /** The limit for all spending together. Only "spent" is filled in when none is set. */
    public Map<String, Object> getOverall(String email) {
        LocalDate today = LocalDate.now(clock);
        YearMonth now = YearMonth.from(today);
        List<BigDecimal> amounts = transactionRepository
                .findByUserEmailAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(
                        email, now.atDay(1), now.atEndOfMonth()).stream()
                .filter(t -> t.getType() == Transaction.Type.EXPENSE)
                .map(Transaction::getAmount)
                .toList();
        BigDecimal spent = amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal limit = userRepository.findByEmail(email).orElseThrow().getMonthlyBudget();
        if (limit == null) return Map.of("spent", spent);

        // Rent is a much smaller share of everything than of its own category, so more counts as one-off
        BigDecimal oneOffFrom = limit.divide(BigDecimal.TEN, 2, RoundingMode.HALF_UP);
        return progress(limit, spent, estimate(amounts, oneOffFrom, today.getDayOfMonth(), now.lengthOfMonth()));
    }

    /** A null limit removes it. */
    @Transactional
    public void setOverall(String email, BigDecimal limit) {
        userRepository.findByEmail(email).orElseThrow().setMonthlyBudget(limit);
    }

    private static Map<String, Object> progress(BigDecimal limit, BigDecimal spent, BigDecimal projected) {
        String status;
        if (spent.compareTo(limit) > 0) status = "OVER";
        else if (projected.compareTo(limit) > 0) status = "AT_RISK";
        else status = "ON_TRACK";

        BigDecimal percentUsed = limit.signum() > 0
                ? spent.multiply(BigDecimal.valueOf(100)).divide(limit, 0, RoundingMode.DOWN)
                : BigDecimal.ZERO;

        Map<String, Object> result = new HashMap<>();
        result.put("monthlyLimit", limit);
        result.put("spent", spent);
        result.put("projected", projected.setScale(0, RoundingMode.HALF_UP));
        result.put("percentUsed", percentUsed.min(BigDecimal.valueOf(100)).intValue());
        result.put("status", status);
        return result;
    }

    /**
     * Month-end estimate. Everyday spending is extrapolated from the daily pace, but a payment
     * worth half the budget or more (rent, a yearly fee) is counted once, not multiplied.
     */
    static BigDecimal project(List<BigDecimal> amounts, BigDecimal limit, int dayOfMonth, int daysInMonth) {
        return estimate(amounts, limit.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP), dayOfMonth, daysInMonth);
    }

    private static BigDecimal estimate(List<BigDecimal> amounts, BigDecimal oneOffFrom, int dayOfMonth, int daysInMonth) {
        BigDecimal oneOff = BigDecimal.ZERO;
        BigDecimal everyday = BigDecimal.ZERO;
        for (BigDecimal amount : amounts) {
            if (amount.compareTo(oneOffFrom) >= 0) oneOff = oneOff.add(amount);
            else everyday = everyday.add(amount);
        }
        int elapsed = Math.max(dayOfMonth, MIN_DAYS_FOR_PACE);
        return everyday.multiply(BigDecimal.valueOf(daysInMonth))
                .divide(BigDecimal.valueOf(elapsed), 2, RoundingMode.HALF_UP)
                .add(oneOff);
    }

    @Transactional
    public void upsert(String email, BudgetRequest request) {
        Long categoryId = request.categoryId();
        Category category = categoryRepository.findByIdAndUserEmail(categoryId, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid category"));

        Budget budget = budgetRepository.findByCategoryIdAndUserEmail(categoryId, email)
                .orElseGet(() -> {
                    User user = userRepository.findByEmail(email).orElseThrow();
                    return Budget.builder().category(category).user(user).build();
                });
        budget.setMonthlyLimit(request.monthlyLimit());
        budgetRepository.save(budget);
    }

    public void delete(String email, Long id) {
        Budget budget = budgetRepository.findByIdAndUserEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget not found"));
        budgetRepository.delete(budget);
    }
}