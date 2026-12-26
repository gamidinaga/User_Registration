package com.nt.user.dto;

import java.time.Instant;

import com.nt.user.entity.AccountNotificationType;

public record NotificationResponse(
		Long id,
		AccountNotificationType type,
		String title,
		String message,
		Instant createdAt,
		Instant readAt) {
}