package com.nt.user.dto;

import java.util.List;

public record AdminAuditLogPageResponse(
		List<AdminAuditLogResponse> entries,
		int page,
		int size,
		long totalElements,
		int totalPages) {
}