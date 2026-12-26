package com.nt.user.dto;

import com.nt.user.entity.SupportRequestStatus;

import jakarta.validation.constraints.NotNull;

public record SupportRequestStatusUpdateRequest(@NotNull SupportRequestStatus status) {
}