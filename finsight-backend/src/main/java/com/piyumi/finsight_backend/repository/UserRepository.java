package com.piyumi.finsight_backend.repository;

import com.piyumi.finsight_backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);

    /** People who want the daily reminder and have nothing dated that day. */
    @Query("""
            select u from User u where u.notifyDaily = true
              and not exists (select 1 from Transaction t where t.user = u and t.transactionDate = :date)
            """)
    List<User> findWithoutEntriesOn(LocalDate date);
}
