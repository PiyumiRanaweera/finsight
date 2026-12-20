package com.piyumi.finsight_backend.dto;

import jakarta.validation.constraints.*;

public record ImportPreviewRequest(
        @NotBlank @Size(max = 1_000_000, message = "CSV file is too large (max 1MB)") String csv
) {}
