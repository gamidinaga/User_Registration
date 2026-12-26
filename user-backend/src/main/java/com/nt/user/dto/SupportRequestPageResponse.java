package com.nt.user.dto;

import java.util.List;

public record SupportRequestPageResponse(
		List<SupportRequestSummaryResponse> requests,
		int page,
		int size,
		long totalElements,
		int totalPages) {
}