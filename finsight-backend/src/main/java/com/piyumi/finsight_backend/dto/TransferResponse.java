package com.piyumi.finsight_backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransferResponse(
        Long id,
        BigDecimal amount,
        LocalDate transferDate,
        Long fromAccountId,
        String fromAccountName,
        Long toAccountId,
        String toAccountName,
        String note
) {}
