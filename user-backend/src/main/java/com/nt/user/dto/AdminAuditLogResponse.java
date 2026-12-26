package com.nt.user.dto;

import java.time.Instant;

public record AdminAuditLogResponse(
		Long id,
		String actorUsername,
		String action,
		String targetType,
		Long targetId,
		Integer targetUserId,
		String targetUsername,
		String summary,
		Instant occurredAt) {
}