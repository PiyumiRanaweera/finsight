package com.piyumi.finsight_backend.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "recurring_transactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecurringTransaction {

    public enum Frequency {
        DAILY, WEEKLY, MONTHLY, YEARLY;

        LocalDate after(LocalDate start, int periods) {
            return switch (this) {
                case DAILY -> start.plusDays(periods);
                case WEEKLY -> start.plusWeeks(periods);
                case MONTHLY -> start.plusMonths(periods);
                case YEARLY -> start.plusYears(periods);
            };
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Transaction.Type type;

    @Column(nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Frequency frequency;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private int periodsPassed;

    @Column(nullable = false)
    private LocalDate nextDate;

    private Integer remaining; // null = no end

    @Column(nullable = false)
    private boolean active;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id")
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    public void startOn(LocalDate date) {
        startDate = date;
        periodsPassed = 0;
        nextDate = date;
    }

    /** Counted from the start date, so a payment on the 31st returns to the 31st after February. */
    public void moveToNextDate() {
        periodsPassed++;
        nextDate = frequency.after(startDate, periodsPassed);
    }

    public boolean isFinished() {
        return remaining != null && remaining == 0;
    }

    public boolean isDue(LocalDate today) {
        return active && !isFinished() && !nextDate.isAfter(today);
    }
}
