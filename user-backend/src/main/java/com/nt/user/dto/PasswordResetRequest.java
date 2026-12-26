package com.nt.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordResetRequest(
		@NotBlank(message = "Email is required")
		@Email(message = "Enter a valid email address")
		@Size(max = 50, message = "Email cannot exceed 50 characters")
		String email) {

	@Override
	public String toString() {
		return "PasswordResetRequest[email=[REDACTED]]";
	}
}