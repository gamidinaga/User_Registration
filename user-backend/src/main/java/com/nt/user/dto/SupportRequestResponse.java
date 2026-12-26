package com.nt.user.dto;

import java.time.Instant;
import java.util.List;

import com.nt.user.entity.SupportRequestStatus;

public record SupportRequestResponse(
		Long id,
		String requesterUsername,
		String subject,
		SupportRequestStatus status,
		Instant createdAt,
		Instant updatedAt,
		List<SupportRequestMessageResponse> messages) {
}