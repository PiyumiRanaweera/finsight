package com.piyumi.finsight_backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

/** The shape browsers produce with PushSubscription.toJSON(). */
public record PushSubscriptionRequest(
        @NotBlank @Size(max = 1000) String endpoint,
        @NotNull @Valid Keys keys
) {
    public record Keys(@NotBlank @Size(max = 200) String p256dh, @NotBlank @Size(max = 50) String auth) {}
}
