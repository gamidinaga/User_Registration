package com.nt.user.dto;

import java.time.Instant;

import com.nt.user.entity.UserSessionHistoryStatus;

public record UserSessionHistoryResponse(
		Long id,
		Instant startedAt,
		Instant lastActivityAt,
		Instant endedAt,
		UserSessionHistoryStatus status,
		boolean current) {
}