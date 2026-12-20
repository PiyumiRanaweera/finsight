package com.piyumi.finsight_backend.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/** An account is only missing when editing a transfer whose account has been deleted. */
public record TransferRequest(
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @NotNull LocalDate transferDate,
        Long fromAccountId,
        Long toAccountId,
        @Size(max = 255) String note
) {}
