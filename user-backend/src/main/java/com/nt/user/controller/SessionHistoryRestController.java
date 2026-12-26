package com.nt.user.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nt.common.response.ApiResponse;
import com.nt.user.dto.LoginResponse;
import com.nt.user.dto.UserSessionHistoryResponse;
import com.nt.user.entity.UserRole;
import com.nt.user.repository.UserRegistrationRepository;
import com.nt.user.service.SessionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Session History API", description = "Review and revoke authenticated sessions")
public class SessionHistoryRestController {

	private final SessionService sessionService;
	private final UserRegistrationRepository userRegistrationRepository;

	public SessionHistoryRestController(
			SessionService sessionService,
			UserRegistrationRepository userRegistrationRepository) {
		this.sessionService = sessionService;
		this.userRegistrationRepository = userRegistrationRepository;
	}

	@Operation(summary = "Get the current user's recent sessions")
	@GetMapping("/auth/sessions")
	@RequiresSession
	public ResponseEntity<ApiResponse<List<UserSessionHistoryResponse>>> getMySessions(HttpServletRequest request) {
		return ResponseEntity.ok(ApiResponse.success(
				"Session history retrieved successfully",
				sessionService.sessionHistory(request.getSession(false))));
	}

	@Operation(summary = "Revoke one of the current user's other sessions")
	@PatchMapping("/auth/sessions/{historyId}/revoke")
	@RequiresSession
	public ResponseEntity<ApiResponse<Void>> revokeSession(
			@PathVariable long historyId,
			HttpServletRequest request) {
		LoginResponse user = sessionService.authenticatedUser(request.getSession(false));
		try {
			if (!sessionService.revokeSession(user.username(), historyId, request.getSession(false))) {
				return ResponseEntity.status(HttpStatus.NOT_FOUND)
						.body(ApiResponse.failure("No active session was found for this account"));
			}
		} catch (IllegalArgumentException exception) {
			return ResponseEntity.badRequest().body(ApiResponse.failure(exception.getMessage()));
		}
		return ResponseEntity.ok(ApiResponse.success("Session revoked successfully"));
	}

	@Operation(summary = "Get a user's recent sessions as an administrator")
	@GetMapping("/users/{userId}/sessions")
	@RequiresSession
	@RequiresRole(UserRole.ADMIN)
	public ResponseEntity<ApiResponse<List<UserSessionHistoryResponse>>> getUserSessions(@PathVariable int userId) {
		if (userRegistrationRepository.findById(userId).isEmpty()) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND)
					.body(ApiResponse.failure("User account was not found"));
		}
		return ResponseEntity.ok(ApiResponse.success(
				"User session history retrieved successfully",
				sessionService.sessionHistoryForAccount(userId)));
	}
}