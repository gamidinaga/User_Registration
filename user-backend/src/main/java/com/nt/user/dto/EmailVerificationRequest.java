package com.nt.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmailVerificationRequest(
		@NotBlank(message = "Email is required")
		@Email(message = "Enter a valid email address")
		@Size(max = 50, message = "Email cannot exceed 50 characters")
		String email,
		@NotBlank(message = "Verification code is required")
		@Pattern(regexp = "\\d{8}", message = "Enter the 8-digit verification code")
		String code) {

	@Override
	public String toString() {
		return "EmailVerificationRequest[email=" + email + ", code=[REDACTED]]";
	}
}