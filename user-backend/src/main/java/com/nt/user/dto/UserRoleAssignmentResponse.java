package com.nt.user.dto;

import com.nt.user.entity.UserRole;

public record UserRoleAssignmentResponse(int userId, String username, UserRole role) {
}