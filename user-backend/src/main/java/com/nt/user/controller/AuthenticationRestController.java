package com.nt.user.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import com.nt.common.response.ApiResponse;
import com.nt.user.dto.AuthSessionResponse;
import com.nt.user.dto.LoginRequest;
import com.nt.user.dto.LoginResultResponse;
import com.nt.user.dto.LoginResponse;
import com.nt.user.dto.PasswordChangeRequest;
import com.nt.user.dto.PasswordResetConfirmRequest;
import com.nt.user.dto.PasswordResetRequest;
import com.nt.user.service.AuthenticationService;
import com.nt.user.service.SessionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true", allowedHeaders = {"Content-Type", "X-CSRF-TOKEN", "Authorization"})
@Tag(name = "Authentication API", description = "Login and session management")
public class AuthenticationRestController {

	private final AuthenticationService authenticationService;
	private final SessionService sessionService;

	public AuthenticationRestController(AuthenticationService authenticationService, SessionService sessionService) {
		this.authenticationService = authenticationService;
		this.sessionService = sessionService;
	}

	@Operation(summary = "Log in with username and password")
	@PostMapping("/login")
	public ResponseEntity<ApiResponse<LoginResultResponse>> login(
			@Valid @RequestBody LoginRequest request,
			HttpServletRequest servletRequest) {
		LoginResponse user = authenticationService.authenticate(request);
		AuthSessionResponse session = sessionService.startSession(servletRequest, user);
		LoginResultResponse result = new LoginResultResponse(
				user.username(), user.fullName(), user.email(), user.role(), session.accessToken());
		return ResponseEntity.ok(ApiResponse.success("Login successful", result));
	}

	@Operation(summary = "Restore the current authenticated session")
	@GetMapping("/session")
	public ResponseEntity<ApiResponse<AuthSessionResponse>> session(HttpServletRequest request) {
		AuthSessionResponse currentSession = sessionService.currentSession(request);
		if (currentSession == null) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
					.body(ApiResponse.failure("Your session has expired or you are not signed in"));
		}
		return ResponseEntity.ok(ApiResponse.success("Session is active", currentSession));
	}

	@Operation(summary = "Refresh the current session after user activity")
	@PostMapping("/activity")
	@RequiresSession
	public ResponseEntity<ApiResponse<AuthSessionResponse>> activity(HttpServletRequest request) {
		return ResponseEntity.ok(ApiResponse.success("Session activity recorded", sessionService.refreshSession(request)));
	}

	@Operation(summary = "Sign out and invalidate the current session")
	@PostMapping("/logout")
	@RequiresSession
	public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest request) {
		sessionService.endSession(request);
		return ResponseEntity.ok(ApiResponse.success("Logout successful"));
	}

	@Operation(summary = "Change the current user's password")
	@PostMapping("/password/change")
	@RequiresSession
	public ResponseEntity<ApiResponse<Void>> changePassword(
			@Valid @RequestBody PasswordChangeRequest passwordRequest,
			HttpServletRequest request) {
		LoginResponse user = sessionService.authenticatedUser(request.getSession(false));
		authenticationService.changePassword(user.username(), passwordRequest);
		return ResponseEntity.ok(ApiResponse.success("Password changed successfully"));
	}

	@Operation(summary = "Request a password reset code")
	@PostMapping("/password-reset/request")
	public ResponseEntity<ApiResponse<Void>> requestPasswordReset(
			@Valid @RequestBody PasswordResetRequest resetRequest) {
		authenticationService.requestPasswordReset(resetRequest);
		return ResponseEntity.ok(ApiResponse.success(
				"If an account exists for that email, password reset instructions have been sent."));
	}

	@Operation(summary = "Confirm a password reset code")
	@PostMapping("/password-reset/confirm")
	public ResponseEntity<ApiResponse<Void>> confirmPasswordReset(
			@Valid @RequestBody PasswordResetConfirmRequest resetRequest) {
		authenticationService.confirmPasswordReset(resetRequest);
		return ResponseEntity.ok(ApiResponse.success("Password has been reset successfully"));
	}
}