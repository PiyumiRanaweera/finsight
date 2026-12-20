package com.piyumi.finsight_backend.dto;

import com.piyumi.finsight_backend.entity.RecurringTransaction;
import com.piyumi.finsight_backend.entity.Transaction;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurringResponse(
        Long id,
        BigDecimal amount,
        Transaction.Type type,
        String description,
        RecurringTransaction.Frequency frequency,
        LocalDate nextDate,
        Integer remaining,
        boolean active,
        Long categoryId,
        String categoryName,
        String categoryIcon,
        Long accountId,
        String accountName
) {}
