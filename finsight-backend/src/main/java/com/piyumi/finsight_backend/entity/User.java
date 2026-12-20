package com.piyumi.finsight_backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "users") // "user" is a reserved word in PostgreSQL!
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password; // will store BCrypt hash, never plain text

    @Column(nullable = false)
    private String fullName;

    @Column(precision = 12, scale = 2)
    private BigDecimal monthlyBudget; // for all spending; null = not set

    @Builder.Default
    @Column(nullable = false)
    private boolean notifyBills = true;

    @Builder.Default
    @Column(nullable = false)
    private boolean notifyBudgets = true;

    @Builder.Default
    @Column(nullable = false)
    private boolean notifyDaily = false;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}