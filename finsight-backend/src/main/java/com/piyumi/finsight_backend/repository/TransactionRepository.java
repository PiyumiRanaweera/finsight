package com.piyumi.finsight_backend.repository;

import com.piyumi.finsight_backend.entity.Transaction;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    record DailyTotal(LocalDate date, Transaction.Type type, BigDecimal total) {}

    record CategoryTotal(String category, String icon, BigDecimal total) {}

    @EntityGraph(attributePaths = {"category", "account"})
    List<Transaction> findByUserEmailOrderByTransactionDateDescIdDesc(String email);

    @EntityGraph(attributePaths = {"category", "account"})
    List<Transaction> findByUserEmailAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(
            String email, LocalDate start, LocalDate end);

    Optional<Transaction> findByIdAndUserEmail(Long id, String email);

    long countByUserEmail(String email);

    /** Net of everything before the given date: the balance carried into it. */
    @Query("""
            select coalesce(sum(case when t.type = INCOME then t.amount else -t.amount end), 0)
            from Transaction t
            where t.user.email = :email and t.transactionDate < :date
            """)
    BigDecimal balanceBefore(String email, LocalDate date);

    @Query("""
            select t.transactionDate, t.type, sum(t.amount)
            from Transaction t
            where t.user.email = :email and t.transactionDate between :start and :end
            group by t.transactionDate, t.type
            """)
    List<DailyTotal> dailyTotals(String email, LocalDate start, LocalDate end);

    @Query("""
            select coalesce(c.name, 'Uncategorized'), c.icon, sum(t.amount)
            from Transaction t left join t.category c
            where t.user.email = :email and t.type = :type
              and t.transactionDate between :start and :end
            group by c.id, c.name, c.icon
            order by sum(t.amount) desc
            """)
    List<CategoryTotal> totalsByCategory(String email, Transaction.Type type, LocalDate start, LocalDate end);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Transaction t set t.category = null where t.category.id = :categoryId")
    void clearCategory(Long categoryId);
}
