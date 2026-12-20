package com.piyumi.finsight_backend.dto;

import com.piyumi.finsight_backend.entity.Account;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/** openingBalance is negative for money owed. */
public record AccountRequest(
        @NotBlank @Size(max = 50) String name,
        @NotNull Account.Type type,
        @NotNull @Digits(integer = 10, fraction = 2) BigDecimal openingBalance
) {}
