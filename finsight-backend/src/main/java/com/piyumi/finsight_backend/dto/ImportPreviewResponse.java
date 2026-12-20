package com.piyumi.finsight_backend.dto;

import com.piyumi.finsight_backend.entity.Transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ImportPreviewResponse(List<Row> rows, int skipped, List<String> warnings) {
    public record Row(
            LocalDate transactionDate,
            String description,
            BigDecimal amount,
            Transaction.Type type,
            Long categoryId,
            boolean duplicate // the user already has an identical transaction
    ) {}
}
