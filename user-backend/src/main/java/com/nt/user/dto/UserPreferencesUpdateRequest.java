package com.nt.user.dto;

import jakarta.validation.constraints.NotNull;

public record UserPreferencesUpdateRequest(
		@NotNull Boolean showUnreadBadge,
		@NotNull Boolean compactLayout) {
}