package com.piyumi.finsight_backend.dto;

import com.piyumi.finsight_backend.entity.RecurringTransaction;
import com.piyumi.finsight_backend.entity.Transaction;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * nextDate is required for a new one. When editing, leave it out to keep the current schedule.
 * remaining is how many more times it repeats; null means no end.
 */
public record RecurringRequest(
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @NotNull Transaction.Type type,
        @NotBlank @Size(max = 255) String description,
        @NotNull RecurringTransaction.Frequency frequency,
        LocalDate nextDate,
        @Min(1) @Max(1000) Integer remaining,
        Long categoryId,
        Long accountId
) {}
