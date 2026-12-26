package com.nt.user.controller;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.nexalog.api.Logger;
import com.nexalog.api.LoggerFactory;
import com.nt.common.exception.UserNotFoundException;
import com.nt.common.response.ApiResponse;
import com.nt.common.utils.Country;
import com.nt.common.utils.State;
import com.nt.user.dto.EmailVerificationRequest;
import com.nt.user.dto.UserRegistrationDto;
import com.nt.user.dto.UserRoleAssignmentRequest;
import com.nt.user.dto.UserRoleAssignmentResponse;
import com.nt.user.dto.UserSummaryResponse;
import com.nt.user.entity.UserRegistration;
import com.nt.user.entity.UserRole;
import com.nt.user.service.UserRegistrationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import com.nt.user.dto.UserProfileUpdateRequest;
import com.nt.user.dto.LoginResponse;
import com.nt.user.service.SessionService;

@RestController
@RequestMapping("/api/v1")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true", allowedHeaders = {"Content-Type", "X-CSRF-TOKEN", "Authorization"})
@Tag(name = "User Registration API", description = "CRUD, account activation, and reference lookup endpoints")
public class UserRegistrationRestController {

	private static final Logger logger = LoggerFactory.getLogger(UserRegistrationRestController.class);

	@Autowired
	private UserRegistrationService service;

	@Autowired
	private SessionService sessionService;

	@Operation(summary = "Get the current authenticated user's profile")
	@GetMapping("/users/me")
	@RequiresSession
	public ResponseEntity<ApiResponse<UserRegistrationDto>> getMyProfile(HttpServletRequest request) {
		LoginResponse user = sessionService.authenticatedUser(request.getSession(false));
		UserRegistrationDto profile = service.getCurrentUserProfile(user.username());
		return ResponseEntity.ok(ApiResponse.success("Profile retrieved successfully", profile));
	}

	@Operation(summary = "Update the current authenticated user's profile")
	@PutMapping("/users/me")
	@RequiresSession
	public ResponseEntity<ApiResponse<UserRegistrationDto>> updateMyProfile(
			@Valid @RequestBody UserProfileUpdateRequest profileRequest,
			HttpServletRequest request) {
		LoginResponse currentUser = sessionService.authenticatedUser(request.getSession(false));
		UserRegistrationDto updated = service.updateCurrentUserProfile(currentUser.username(), profileRequest);
		sessionService.updateAuthenticatedUser(request, new LoginResponse(
				updated.getUsername(),
				updated.getFirstName() + " " + updated.getLastName(),
				updated.getEmail(),
				currentUser.role()));
		return ResponseEntity.ok(ApiResponse.success("Profile updated successfully", updated));
	}

	@Operation(summary = "Get all registered users")
	@GetMapping("/users")
	@RequiresSession
	@RequiresRole(UserRole.ADMIN)
	public ResponseEntity<ApiResponse<List<UserRegistrationDto>>> getAllUsers() {
		logger.info("Fetching all registered users");
		List<UserRegistrationDto> users = service.getAllUsers();
		logger.debug("Retrieved {} users", users.size());
		return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", users));
	}

	@Operation(summary = "Get a single user by ID")
	@GetMapping("/users/{id}")
	@RequiresSession
	@RequiresRole(UserRole.ADMIN)
	public ResponseEntity<ApiResponse<UserRegistrationDto>> getUserById(@PathVariable("id") int id) {
		logger.info("Fetching user details for ID: {}", id);
		UserRegistrationDto dto = service.loadUserById(id);
		if (dto == null) {
			logger.warn("User not found for ID: {}", id);
			throw new UserNotFoundException(id);
		}
		return ResponseEntity.ok(ApiResponse.success("User retrieved successfully", dto));
	}

	@Operation(summary = "Assign the administrator role to a registered user")
	@PatchMapping("/users/{id}/role")
	@RequiresSession
	@RequiresRole(UserRole.ADMIN)
	public ResponseEntity<ApiResponse<UserRoleAssignmentResponse>> assignUserRole(
			@PathVariable("id") int id,
			@Valid @RequestBody UserRoleAssignmentRequest request,
			HttpServletRequest servletRequest) {
		LoginResponse actor = sessionService.authenticatedUser(servletRequest.getSession(false));
		UserRoleAssignmentResponse assignment = service.assignUserRole(id, request.role(), actor.username());
		return ResponseEntity.ok(ApiResponse.success("Administrator role assigned successfully", assignment));
	}

	@Operation(summary = "Register a new user")
	@ResponseStatus(HttpStatus.CREATED)
	@PostMapping("/users")
	public ResponseEntity<ApiResponse<UserSummaryResponse>> createUser(@Valid @RequestBody UserRegistrationDto dto) {
		logger.info("Received user registration request for email: {}", dto.getEmail());
		if (dto.getPassword() == null || dto.getPassword().isBlank()) {
			logger.warn("Registration rejected: password missing for email {}", dto.getEmail());
			return ResponseEntity
					.badRequest()
					.body(ApiResponse.validationFailure("Validation failed for one or more fields",
							Map.of("password", "Password is required")));
		}
		if (dto.getUsername() == null || dto.getUsername().isBlank()) {
			dto.setUsername(dto.getFirstName() + "" + dto.getLastName());
		}
		UserRegistration created = service.createUser(dto);
		UserSummaryResponse summary = new UserSummaryResponse(
				created.getId(),
				created.getFirstName() + " " + created.getLastName(),
				created.getUserCredentials().getUsername(),
				created.getEmail(),
				created.getUserCredentials().getUserStatus().name()
		);
		logger.info("User registered successfully with ID: {}", created.getId());
		return ResponseEntity
				.status(HttpStatus.CREATED)
				.body(ApiResponse.success("User with username " + summary.username() + " created successfully", summary));
	}

	@Operation(summary = "Verify an email address using its one-time code")
	@PostMapping("/users/verify-email")
	public ResponseEntity<ApiResponse<Void>> verifyEmail(@Valid @RequestBody EmailVerificationRequest request) {
		String message = service.verifyEmail(request.email(), request.code());
		return ResponseEntity.ok(ApiResponse.success(message, null));
	}

	@Operation(summary = "Update an existing user by ID")
	@PutMapping("/users/{id}")
	@RequiresSession
	@RequiresRole(UserRole.ADMIN)
	public ResponseEntity<ApiResponse<UserSummaryResponse>> updateUser(
			@PathVariable("id") int id,
			@Valid @RequestBody UserRegistrationDto dto,
			HttpServletRequest request) {
		logger.info("Received update request for user ID: {}", id);
		dto.setUserid(id);
		if (dto.getUsername() == null || dto.getUsername().isBlank()) {
			dto.setUsername(dto.getFirstName() + "" + dto.getLastName());
		}
		LoginResponse actor = sessionService.authenticatedUser(request.getSession(false));
		UserRegistration updated = service.updateUser(dto, actor.username());
		UserSummaryResponse summary = new UserSummaryResponse(
				updated.getId(),
				updated.getFirstName() + " " + updated.getLastName(),
				updated.getUserCredentials().getUsername(),
				updated.getEmail(),
				updated.getUserCredentials().getUserStatus().name()
		);
		logger.info("User updated successfully for ID: {}", id);
		return ResponseEntity.ok(ApiResponse.success("User with ID " + id + " updated successfully", summary));
	}

	@Operation(summary = "Delete a user by ID")
	@DeleteMapping("/users/{id}")
	@RequiresSession
	@RequiresRole(UserRole.ADMIN)
	public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable("id") int id, HttpServletRequest request) {
		logger.info("Received delete request for user ID: {}", id);
		LoginResponse actor = sessionService.authenticatedUser(request.getSession(false));
		String message = service.deleteUserById(id, actor.username());
		logger.info("User deleted successfully for ID: {}", id);
		return ResponseEntity.ok(ApiResponse.success(message, null));
	}

	@Operation(summary = "Verify email link click (GET) and activate user account")
	@GetMapping("/users/activate")
	public ResponseEntity<ApiResponse<Void>> verifyEmailLink(
			@RequestParam("id") int userId,
			@RequestParam("token") String token) {
		logger.info("Received email verification link click for user ID: {}", userId);
		String message = service.updateUserStatus(userId, token);
		return ResponseEntity.ok(ApiResponse.success(message, null));
	}

	@Operation(summary = "Activate a user's account status via REST API (PATCH)")
	@PatchMapping("/users/{id}/activate")
	public ResponseEntity<ApiResponse<Void>> activateUser(
			@PathVariable("id") int userId,
			@RequestParam("token") String token) {
		logger.info("Received PATCH activation request for user ID: {}", userId);
		String message = service.updateUserStatus(userId, token);
		return ResponseEntity.ok(ApiResponse.success(message, null));
	}

	@Operation(summary = "Activate a CREATED account after email delivery failure")
	@PatchMapping("/users/{id}/admin-activate")
	@RequiresSession
	@RequiresRole(UserRole.ADMIN)
	public ResponseEntity<ApiResponse<Void>> adminActivateUser(
			@PathVariable("id") int userId,
			HttpServletRequest request) {
		LoginResponse actor = sessionService.authenticatedUser(request.getSession(false));
		String message = service.adminActivateUser(userId, actor.username());
		return ResponseEntity.ok(ApiResponse.success(message, null));
	}

	@Operation(summary = "Get all countries for dropdown")
	@GetMapping("/countries")
	public ResponseEntity<ApiResponse<List<Country>>> getCountries() {
		logger.debug("Fetching all countries");
		return ResponseEntity.ok(ApiResponse.success("Countries retrieved successfully", service.findAllCountryList()));
	}

	@Operation(summary = "Get all states for dropdown")
	@GetMapping("/states")
	public ResponseEntity<ApiResponse<List<State>>> getStates() {
		logger.debug("Fetching all states");
		return ResponseEntity.ok(ApiResponse.success("States retrieved successfully", service.findAllStateList()));
	}

	@Operation(summary = "Get supported languages")
	@GetMapping("/languages")
	public ResponseEntity<ApiResponse<List<Map<String, String>>>> getLanguages() {
		logger.debug("Fetching supported languages");
		List<Map<String, String>> langs = List.of(
				Map.of("id", "11", "name", "Telugu"),
				Map.of("id", "12", "name", "English"),
				Map.of("id", "13", "name", "Hindi")
		);
		return ResponseEntity.ok(ApiResponse.success("Languages retrieved successfully", langs));
	}
}
