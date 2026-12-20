package com.piyumi.finsight_backend.dto;

import jakarta.validation.constraints.*;

public record ScanReceiptRequest(
        // 5 MB of image is about 7 million base64 characters
        @NotBlank @Size(max = 7_000_000, message = "Image too large (max 5MB)") String image,
        @NotNull @Pattern(regexp = "image/(jpeg|png|webp|heic|heif)",
                message = "Please use a JPEG, PNG, WebP or HEIC image") String mimeType
) {}
