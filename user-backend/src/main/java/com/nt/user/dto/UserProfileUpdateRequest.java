package com.nt.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserProfileUpdateRequest(
		@NotBlank(message = "Username is required")
		@Size(max = 100, message = "Username cannot exceed 100 characters")
		String username,
		@NotBlank(message = "Email is required")
		@Email(message = "Please provide a valid email address")
		@Size(max = 50, message = "Email cannot exceed 50 characters")
		String email,
		@Size(max = 255, message = "Phone number cannot exceed 255 characters")
		String phone) {
}