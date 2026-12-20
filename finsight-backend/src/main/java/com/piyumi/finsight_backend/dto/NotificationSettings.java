package com.piyumi.finsight_backend.dto;

import jakarta.validation.constraints.NotNull;

public record NotificationSettings(@NotNull Boolean bills, @NotNull Boolean budgets, @NotNull Boolean daily) {}
