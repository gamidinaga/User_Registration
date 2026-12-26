package com.nt.user.dto;

import java.time.Instant;

import com.nt.user.entity.SupportRequestStatus;

public record SupportRequestSummaryResponse(
		Long id,
		String requesterUsername,
		String subject,
		SupportRequestStatus status,
		Instant createdAt,
		Instant updatedAt) {
}