package com.piyumi.finsight_backend.repository;

import com.piyumi.finsight_backend.entity.Transfer;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    @EntityGraph(attributePaths = {"fromAccount", "toAccount"})
    List<Transfer> findByUserEmailOrderByTransferDateDescIdDesc(String email);

    @EntityGraph(attributePaths = {"fromAccount", "toAccount"})
    List<Transfer> findByUserEmailAndTransferDateBetweenOrderByTransferDateDescIdDesc(
            String email, LocalDate start, LocalDate end);

    Optional<Transfer> findByIdAndUserEmail(Long id, String email);

    /** Removes transfers that would have no account left once this one is deleted. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            delete from Transfer t
            where (t.fromAccount.id = :accountId and t.toAccount.id is null)
               or (t.toAccount.id = :accountId and t.fromAccount.id is null)
            """)
    void deleteOnlyTouching(Long accountId);
}
