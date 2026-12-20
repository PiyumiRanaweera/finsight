package com.piyumi.finsight_backend.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record AddMoneyRequest(
        @NotNull @Positive(message = "Amount must be positive") @Digits(integer = 10, fraction = 2) BigDecimal amount
) {}
