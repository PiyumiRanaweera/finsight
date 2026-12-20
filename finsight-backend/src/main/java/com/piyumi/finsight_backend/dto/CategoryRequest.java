package com.piyumi.finsight_backend.dto;

import com.piyumi.finsight_backend.entity.Transaction;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** type defaults to EXPENSE, and can't be changed later. icon is optional. */
public record CategoryRequest(
        @NotBlank @Size(max = 50) String name,
        Transaction.Type type,
        @Pattern(regexp = "[a-z-]{1,30}") String icon
) {}
