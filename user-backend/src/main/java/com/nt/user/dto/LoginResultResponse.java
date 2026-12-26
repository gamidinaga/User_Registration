package com.nt.user.dto;

import com.nt.user.entity.UserRole;

public record LoginResultResponse(
		String username,
		String fullName,
		String email,
		UserRole role,
		String accessToken) {
}