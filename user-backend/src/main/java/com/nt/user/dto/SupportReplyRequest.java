package com.nt.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SupportReplyRequest(@NotBlank @Size(max = 4000) String message) {
}