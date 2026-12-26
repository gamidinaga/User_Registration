package com.nt.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SupportRequestCreateRequest(
		@NotBlank @Size(max = 120) String subject,
		@NotBlank @Size(max = 4000) String message) {
}