package com.nt.user.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nt.common.response.ApiResponse;
import com.nt.user.dto.LoginResponse;
import com.nt.user.dto.UserPreferencesResponse;
import com.nt.user.dto.UserPreferencesUpdateRequest;
import com.nt.user.service.SessionService;
import com.nt.user.service.UserPreferencesService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/users/me/preferences")
@Tag(name = "User Preferences API", description = "Read and update the authenticated user's workspace preferences")
public class UserPreferencesRestController {

	private final UserPreferencesService preferencesService;
	private final SessionService sessionService;

	public UserPreferencesRestController(UserPreferencesService preferencesService, SessionService sessionService) {
		this.preferencesService = preferencesService;
		this.sessionService = sessionService;
	}

	@Operation(summary = "Get the current user's preferences")
	@GetMapping
	@RequiresSession
	public ResponseEntity<ApiResponse<UserPreferencesResponse>> getMyPreferences(HttpServletRequest request) {
		LoginResponse user = sessionService.authenticatedUser(request.getSession(false));
		return ResponseEntity.ok(ApiResponse.success(
				"Preferences retrieved successfully",
				preferencesService.findForUser(user.username())));
	}

	@Operation(summary = "Update the current user's preferences")
	@PutMapping
	@RequiresSession
	public ResponseEntity<ApiResponse<UserPreferencesResponse>> updateMyPreferences(
			@Valid @RequestBody UserPreferencesUpdateRequest updateRequest,
			HttpServletRequest request) {
		LoginResponse user = sessionService.authenticatedUser(request.getSession(false));
		return ResponseEntity.ok(ApiResponse.success(
				"Preferences updated successfully",
				preferencesService.updateForUser(user.username(), updateRequest)));
	}
}