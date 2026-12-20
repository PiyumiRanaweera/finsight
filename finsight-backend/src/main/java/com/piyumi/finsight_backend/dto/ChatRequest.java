package com.piyumi.finsight_backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

public record ChatRequest(
        @NotBlank @Size(max = 1000) String question,
        @Valid @Size(max = 10) List<Message> history
) {
    public record Message(
            @NotNull @Pattern(regexp = "user|assistant") String role,
            @NotNull @Size(max = 4000) String content
    ) {}
}
