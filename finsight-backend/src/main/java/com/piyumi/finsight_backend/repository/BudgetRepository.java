package com.piyumi.finsight_backend.repository;

import com.piyumi.finsight_backend.entity.Budget;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {
    @EntityGraph(attributePaths = "category")
    List<Budget> findByUserEmail(String email);
    Optional<Budget> findByIdAndUserEmail(Long id, String email);
    Optional<Budget> findByCategoryIdAndUserEmail(Long categoryId, String email);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Budget b where b.category.id = :categoryId")
    void deleteForCategory(Long categoryId);
}
