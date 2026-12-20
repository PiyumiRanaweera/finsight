package com.piyumi.finsight_backend.dto;

import com.piyumi.finsight_backend.entity.Transaction;
import jakarta.validation.constraints.*;

/** type is optional, and limits the suggestion to categories of that type. */
public record SuggestCategoryRequest(@NotBlank @Size(max = 255) String description, Transaction.Type type) {}
