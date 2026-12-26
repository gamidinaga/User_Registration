package com.nt.user.dto;

import com.nt.user.entity.UserRole;

import jakarta.validation.constraints.NotNull;

public record UserRoleAssignmentRequest(@NotNull UserRole role) {
}