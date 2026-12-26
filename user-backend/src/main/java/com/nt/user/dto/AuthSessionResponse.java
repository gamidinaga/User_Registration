package com.nt.user.dto;

public record AuthSessionResponse(
		LoginResponse user,
		String csrfToken,
		long expiresAt,
		long idleTimeoutSeconds,
		String accessToken) {
}