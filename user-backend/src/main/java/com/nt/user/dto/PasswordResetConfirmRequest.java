package com.nt.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordResetConfirmRequest(
		@NotBlank(message = "Email is required")
		@Email(message = "Enter a valid email address")
		@Size(max = 50, message = "Email cannot exceed 50 characters")
		String email,
		@NotBlank(message = "Reset code is required")
		@Pattern(regexp = "\\d{8}", message = "Enter the 8-digit password reset code")
		String code,
		@NotBlank(message = "New password is required")
		@Size(min = 4, max = 50, message = "Password must be between 4 and 50 characters")
		String newPassword) {

	@Override
	public String toString() {
		return "PasswordResetConfirmRequest[email=[REDACTED], code=[REDACTED], newPassword=[REDACTED]]";
	}
}