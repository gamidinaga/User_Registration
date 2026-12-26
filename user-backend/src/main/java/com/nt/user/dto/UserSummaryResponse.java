package com.nt.user.dto;

public record UserSummaryResponse(
        int userid,
        String fullName,
        String username,
        String email,
        String status
) {}