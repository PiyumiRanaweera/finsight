package com.piyumi.finsight_backend.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record OverallBudgetRequest(
        @NotNull @Positive(message = "Limit must be positive") @Digits(integer = 10, fraction = 2) BigDecimal monthlyLimit
) {}
