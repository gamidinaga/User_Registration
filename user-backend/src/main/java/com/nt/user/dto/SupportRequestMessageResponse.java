package com.nt.user.dto;

import java.time.Instant;

import com.nt.user.entity.UserRole;

public record SupportRequestMessageResponse(
		Long id,
		String authorUsername,
		UserRole authorRole,
		String message,
		Instant createdAt) {
}