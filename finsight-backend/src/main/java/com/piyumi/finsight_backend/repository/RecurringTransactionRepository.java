package com.piyumi.finsight_backend.repository;

import com.piyumi.finsight_backend.entity.RecurringTransaction;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RecurringTransactionRepository extends JpaRepository<RecurringTransaction, Long> {

    @EntityGraph(attributePaths = {"category", "account"})
    List<RecurringTransaction> findByUserEmailOrderByNextDateAscIdAsc(String email);

    @Query("""
            select r.id from RecurringTransaction r
            where r.active = true and r.nextDate <= :today and (r.remaining is null or r.remaining > 0)
            """)
    List<Long> findDueIds(LocalDate today);

    @EntityGraph(attributePaths = "user")
    @Query("""
            select r from RecurringTransaction r
            where r.active = true and r.nextDate = :date and (r.remaining is null or r.remaining > 0)
            """)
    List<RecurringTransaction> findActiveOn(LocalDate date);

    // Both lock the row, so one date can never be added twice
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RecurringTransaction r where r.id = :id")
    Optional<RecurringTransaction> lockById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RecurringTransaction r where r.id = :id and r.user.email = :email")
    Optional<RecurringTransaction> lockByIdAndUserEmail(Long id, String email);
}
