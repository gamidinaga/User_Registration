package com.nt.user.dto;

import com.nt.user.entity.UserRole;

public record LoginResponse(String username, String fullName, String email, UserRole role) {

	public LoginResponse(String username, String fullName, String email) {
		this(username, fullName, email, UserRole.USER);
	}
}