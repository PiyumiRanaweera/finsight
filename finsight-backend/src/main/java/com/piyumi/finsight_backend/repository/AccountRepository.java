package com.piyumi.finsight_backend.repository;

import com.piyumi.finsight_backend.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    record Movement(Long accountId, BigDecimal total) {}

    List<Account> findByUserEmailOrderById(String email);

    Optional<Account> findByIdAndUserEmail(Long id, String email);

    boolean existsByNameAndUserEmail(String name, String email);

    @Query("""
            select t.account.id, sum(case when t.type = INCOME then t.amount else -t.amount end)
            from Transaction t
            where t.user.email = :email and t.account.id is not null and t.transactionDate <= :until
            group by t.account.id
            """)
    List<Movement> transactionTotals(String email, LocalDate until);

    @Query("""
            select t.toAccount.id, sum(t.amount) from Transfer t
            where t.user.email = :email and t.toAccount.id is not null and t.transferDate <= :until
            group by t.toAccount.id
            """)
    List<Movement> transfersIn(String email, LocalDate until);

    @Query("""
            select t.fromAccount.id, -sum(t.amount) from Transfer t
            where t.user.email = :email and t.fromAccount.id is not null and t.transferDate <= :until
            group by t.fromAccount.id
            """)
    List<Movement> transfersOut(String email, LocalDate until);
}
