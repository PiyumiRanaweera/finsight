package com.piyumi.finsight_backend.dto;

import com.piyumi.finsight_backend.entity.Account;

import java.math.BigDecimal;

public record AccountResponse(Long id, String name, Account.Type type, BigDecimal openingBalance, BigDecimal balance) {}
