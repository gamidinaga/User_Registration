package com.nt.user.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.nt.common.response.ApiResponse;
import com.nt.user.dto.LoginResponse;
import com.nt.user.dto.SupportReplyRequest;
import com.nt.user.dto.SupportRequestCreateRequest;
import com.nt.user.dto.SupportRequestPageResponse;
import com.nt.user.dto.SupportRequestResponse;
import com.nt.user.dto.SupportRequestStatusUpdateRequest;
import com.nt.user.entity.SupportRequestStatus;
import com.nt.user.entity.UserRole;
import com.nt.user.service.SessionService;
import com.nt.user.service.SupportRequestService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Support Requests API", description = "User support request and administrator queue operations")
public class SupportRequestRestController {

	private final SupportRequestService supportRequestService;
	private final SessionService sessionService;

	public SupportRequestRestController(SupportRequestService supportRequestService, SessionService sessionService) {
		this.supportRequestService = supportRequestService;
		this.sessionService = sessionService;
	}

	@Operation(summary = "Create a support request")
	@PostMapping("/support/requests")
	@RequiresSession
	public ResponseEntity<ApiResponse<SupportRequestResponse>> createRequest(
			@Valid @RequestBody SupportRequestCreateRequest request,
			HttpServletRequest servletRequest) {
		LoginResponse user = sessionService.authenticatedUser(servletRequest.getSession(false));
		SupportRequestResponse created = supportRequestService.create(user.username(), user.role(), request);
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success("Support request created successfully", created));
	}

	@Operation(summary = "Get the current user's support requests")
	@GetMapping("/support/requests")
	@RequiresSession
	public ResponseEntity<ApiResponse<SupportRequestPageResponse>> getMyRequests(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			HttpServletRequest request) {
		if (invalidPage(page, size)) {
			return invalidPagingResponse();
		}
		LoginResponse user = sessionService.authenticatedUser(request.getSession(false));
		return ResponseEntity.ok(ApiResponse.success(
				"Support requests retrieved successfully",
				supportRequestService.findForUser(user.username(), page, size)));
	}

	@Operation(summary = "Get one of the current user's support requests")
	@GetMapping("/support/requests/{requestId}")
	@RequiresSession
	public ResponseEntity<ApiResponse<SupportRequestResponse>> getMyRequest(
			@PathVariable long requestId,
			HttpServletRequest request) {
		LoginResponse user = sessionService.authenticatedUser(request.getSession(false));
		return ResponseEntity.ok(ApiResponse.success(
				"Support request retrieved successfully",
				supportRequestService.findForUser(user.username(), requestId)));
	}

	@Operation(summary = "Reply to the current user's support request")
	@PostMapping("/support/requests/{requestId}/messages")
	@RequiresSession
	public ResponseEntity<ApiResponse<SupportRequestResponse>> replyAsUser(
			@PathVariable long requestId,
			@Valid @RequestBody SupportReplyRequest reply,
			HttpServletRequest request) {
		LoginResponse user = sessionService.authenticatedUser(request.getSession(false));
		return ResponseEntity.ok(ApiResponse.success(
				"Reply added successfully",
				supportRequestService.replyAsUser(user.username(), user.role(), requestId, reply)));
	}

	@Operation(summary = "Get the administrator support queue")
	@GetMapping("/admin/support/requests")
	@RequiresSession
	@RequiresRole(UserRole.ADMIN)
	public ResponseEntity<ApiResponse<SupportRequestPageResponse>> getAdminQueue(
			@RequestParam(required = false) SupportRequestStatus status,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		if (invalidPage(page, size)) {
			return invalidPagingResponse();
		}
		return ResponseEntity.ok(ApiResponse.success(
				"Support queue retrieved successfully",
				supportRequestService.findForAdmin(status, page, size)));
	}

	@Operation(summary = "Get a support request as an administrator")
	@GetMapping("/admin/support/requests/{requestId}")
	@RequiresSession
	@RequiresRole(UserRole.ADMIN)
	public ResponseEntity<ApiResponse<SupportRequestResponse>> getAdminRequest(@PathVariable long requestId) {
		return ResponseEntity.ok(ApiResponse.success(
				"Support request retrieved successfully",
				supportRequestService.findForAdmin(requestId)));
	}

	@Operation(summary = "Reply to a support request as an administrator")
	@PostMapping("/admin/support/requests/{requestId}/messages")
	@RequiresSession
	@RequiresRole(UserRole.ADMIN)
	public ResponseEntity<ApiResponse<SupportRequestResponse>> replyAsAdmin(
			@PathVariable long requestId,
			@Valid @RequestBody SupportReplyRequest reply,
			HttpServletRequest request) {
		LoginResponse actor = sessionService.authenticatedUser(request.getSession(false));
		return ResponseEntity.ok(ApiResponse.success(
				"Administrator reply added successfully",
				supportRequestService.replyAsAdmin(actor.username(), actor.role(), requestId, reply)));
	}

	@Operation(summary = "Update support request status as an administrator")
	@PatchMapping("/admin/support/requests/{requestId}/status")
	@RequiresSession
	@RequiresRole(UserRole.ADMIN)
	public ResponseEntity<ApiResponse<SupportRequestResponse>> updateStatus(
			@PathVariable long requestId,
			@Valid @RequestBody SupportRequestStatusUpdateRequest statusRequest,
			HttpServletRequest request) {
		LoginResponse actor = sessionService.authenticatedUser(request.getSession(false));
		return ResponseEntity.ok(ApiResponse.success(
				"Support request status updated successfully",
				supportRequestService.updateStatus(actor.username(), requestId, statusRequest.status())));
	}

	private boolean invalidPage(int page, int size) {
		return page < 0 || size < 1 || size > 50;
	}

	private ResponseEntity<ApiResponse<SupportRequestPageResponse>> invalidPagingResponse() {
		return ResponseEntity.badRequest().body(ApiResponse.failure("Pagination values are invalid"));
	}
}