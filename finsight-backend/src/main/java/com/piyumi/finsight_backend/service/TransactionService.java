package com.piyumi.finsight_backend.service;

import com.piyumi.finsight_backend.repository.TransactionRepository.CategoryTotal;
import com.piyumi.finsight_backend.repository.TransactionRepository.DailyTotal;
import java.time.Clock;
import java.util.stream.Collectors;
import com.piyumi.finsight_backend.dto.TransactionRequest;
import com.piyumi.finsight_backend.dto.TransactionResponse;
import com.piyumi.finsight_backend.entity.Account;
import com.piyumi.finsight_backend.entity.Category;
import com.piyumi.finsight_backend.entity.Transaction;
import com.piyumi.finsight_backend.entity.User;
import com.piyumi.finsight_backend.repository.TransactionRepository;
import com.piyumi.finsight_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final CategoryService categoryService;
    private final AccountService accountService;
    private final UserRepository userRepository;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public List<TransactionResponse> getAll(String email, Integer year, Integer month) {
        List<Transaction> transactions;
        if (year != null && month != null) {
            YearMonth ym = YearMonth.of(year, month);
            transactions = transactionRepository
                    .findByUserEmailAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(
                            email, ym.atDay(1), ym.atEndOfMonth());
        } else {
            transactions = transactionRepository.findByUserEmailOrderByTransactionDateDescIdDesc(email);
        }
        return transactions.stream().map(this::toResponse).toList();
    }

    public TransactionResponse create(String email, TransactionRequest request) {
        User user = userRepository.findByEmail(email).orElseThrow();
        Category category = categoryService.resolve(email, request.categoryId());

        Transaction tx = Transaction.builder()
                .amount(request.amount())
                .type(request.type())
                .description(request.description())
                .transactionDate(request.transactionDate())
                .category(category)
                .account(accountService.resolve(email, request.accountId()))
                .user(user)
                .build();
        transactionRepository.save(tx);
        events.publishEvent(new SpendingChanged(email));
        return toResponse(tx);
    }

    public TransactionResponse update(String email, Long id, TransactionRequest request) {
        Transaction tx = transactionRepository.findByIdAndUserEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));
        tx.setAmount(request.amount());
        tx.setType(request.type());
        tx.setDescription(request.description());
        tx.setTransactionDate(request.transactionDate());
        tx.setCategory(categoryService.resolve(email, request.categoryId()));
        tx.setAccount(accountService.resolve(email, request.accountId()));
        transactionRepository.save(tx);
        events.publishEvent(new SpendingChanged(email));
        return toResponse(tx);
    }

    public void delete(String email, Long id) {
        Transaction tx = transactionRepository.findByIdAndUserEmail(id, email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));
        transactionRepository.delete(tx);
    }

    public Map<String, Object> getSummary(String email, int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        List<DailyTotal> totals = transactionRepository.dailyTotals(email, ym.atDay(1), ym.atEndOfMonth());

        BigDecimal income = sum(totals, Transaction.Type.INCOME);
        BigDecimal expenses = sum(totals, Transaction.Type.EXPENSE);
        BigDecimal monthlyNet = income.subtract(expenses);
        BigDecimal openingBalance = transactionRepository.balanceBefore(email, ym.atDay(1));

        Map<String, BigDecimal> byCategory = new HashMap<>();
        transactionRepository.totalsByCategory(email, Transaction.Type.EXPENSE, ym.atDay(1), ym.atEndOfMonth())
                .forEach(c -> byCategory.merge(c.category(), c.total(), BigDecimal::add));

        Map<String, Object> result = new HashMap<>();
        result.put("income", income);
        result.put("expenses", expenses);
        result.put("balance", monthlyNet);          // kept for compatibility
        result.put("openingBalance", openingBalance);
        result.put("closingBalance", openingBalance.add(monthlyNet));
        result.put("byCategory", byCategory);
        return result;
    }

    /** Totals per category, largest first, for one month or (without a month) the whole year. */
    public List<CategoryTotal> getByCategory(String email, Transaction.Type type, int year, Integer month) {
        YearMonth first = YearMonth.of(year, month != null ? month : 1);
        YearMonth last = month != null ? first : YearMonth.of(year, 12);
        return transactionRepository.totalsByCategory(email, type, first.atDay(1), last.atEndOfMonth());
    }

    /** Running balance for each day, starting from the balance carried into the month. */
    public List<Map<String, Object>> getDailyBalances(String email, int year, int month) {
        YearMonth ym = YearMonth.of(year, month);
        Map<LocalDate, BigDecimal> perDay = new HashMap<>();
        for (DailyTotal t : transactionRepository.dailyTotals(email, ym.atDay(1), ym.atEndOfMonth())) {
            perDay.merge(t.date(),
                    t.type() == Transaction.Type.INCOME ? t.total() : t.total().negate(),
                    BigDecimal::add);
        }

        List<Map<String, Object>> result = new ArrayList<>();
        BigDecimal running = transactionRepository.balanceBefore(email, ym.atDay(1));
        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            running = running.add(perDay.getOrDefault(ym.atDay(day), BigDecimal.ZERO));
            result.add(Map.of("day", day, "balance", running));
        }
        return result;
    }

    public List<Map<String, Object>> getMonthlyTrend(String email) {
        YearMonth current = YearMonth.now(clock);
        YearMonth first = current.minusMonths(5);
        Map<YearMonth, List<DailyTotal>> byMonth = transactionRepository
                .dailyTotals(email, first.atDay(1), current.atEndOfMonth()).stream()
                .collect(Collectors.groupingBy(t -> YearMonth.from(t.date())));

        List<Map<String, Object>> result = new ArrayList<>();
        for (YearMonth ym = first; !ym.isAfter(current); ym = ym.plusMonths(1)) {
            List<DailyTotal> totals = byMonth.getOrDefault(ym, List.of());
            result.add(Map.of(
                    "month", ym.getMonth().toString().substring(0, 3), // "FEB"
                    "income", sum(totals, Transaction.Type.INCOME),
                    "expenses", sum(totals, Transaction.Type.EXPENSE)));
        }
        return result;
    }

    private static BigDecimal sum(List<DailyTotal> totals, Transaction.Type type) {
        return totals.stream()
                .filter(t -> t.type() == type)
                .map(DailyTotal::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private TransactionResponse toResponse(Transaction tx) {
        Category category = tx.getCategory();
        Account account = tx.getAccount();
        return new TransactionResponse(
                tx.getId(),
                tx.getAmount(),
                tx.getType(),
                tx.getDescription(),
                tx.getTransactionDate(),
                category != null ? category.getId() : null,
                category != null ? category.getName() : null,
                category != null ? category.getIcon() : null,
                account != null ? account.getId() : null,
                account != null ? account.getName() : null
        );
    }
}