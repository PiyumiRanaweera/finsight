package com.piyumi.finsight_backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

public record ImportConfirmRequest(@NotEmpty @Size(max = 100) List<@Valid @NotNull TransactionRequest> rows) {}
