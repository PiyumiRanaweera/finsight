package com.piyumi.finsight_backend.dto;

import com.piyumi.finsight_backend.entity.Notification;

import java.time.Instant;

public record NotificationResponse(Long id, Notification.Type type, String title, String body, String link,
                                   boolean read, Instant createdAt) {}
