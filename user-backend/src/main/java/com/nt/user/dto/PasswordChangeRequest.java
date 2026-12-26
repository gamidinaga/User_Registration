package com.nt.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordChangeRequest(
		@NotBlank(message = "Current password is required")
		@Size(max = 50, message = "Password cannot exceed 50 characters")
		String currentPassword,
		@NotBlank(message = "New password is required")
		@Size(min = 4, max = 50, message = "Password must be between 4 and 50 characters")
		String newPassword) {

	@Override
	public String toString() {
		return "PasswordChangeRequest[currentPassword=[REDACTED], newPassword=[REDACTED]]";
	}
}