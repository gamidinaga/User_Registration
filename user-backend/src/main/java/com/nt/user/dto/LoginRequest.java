package com.nt.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
		@NotBlank(message = "Username is required")
		@Size(max = 100, message = "Username cannot exceed 100 characters")
		String username,
		@NotBlank(message = "Password is required")
		@Size(max = 50, message = "Password cannot exceed 50 characters")
		String password) {

	@Override
	public String toString() {
		return "LoginRequest[username=" + username + ", password=[REDACTED]]";
	}
}