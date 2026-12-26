package com.nt.user.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.nt.common.response.ApiResponse;
import com.nt.user.dto.LoginResponse;
import com.nt.user.dto.NotificationReadAllResponse;
import com.nt.user.dto.NotificationResponse;
import com.nt.user.dto.NotificationUnreadCountResponse;
import com.nt.user.service.NotificationService;
import com.nt.user.service.SessionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/v1/notifications")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true", allowedHeaders = {"Content-Type", "X-CSRF-TOKEN", "Authorization"})
@Tag(name = "Notification API", description = "Authenticated notification inbox")
public class NotificationRestController {

	private final NotificationService notificationService;
	private final SessionService sessionService;

	public NotificationRestController(NotificationService notificationService, SessionService sessionService) {
		this.notificationService = notificationService;
		this.sessionService = sessionService;
	}

	@Operation(summary = "Get the current user's notifications")
	@GetMapping
	@RequiresSession
	public ResponseEntity<ApiResponse<List<NotificationResponse>>> getNotifications(
			@RequestParam(defaultValue = "false") boolean unreadOnly,
			HttpServletRequest request) {
		LoginResponse user = sessionService.authenticatedUser(request.getSession(false));
		List<NotificationResponse> notifications = notificationService.findForUser(user.username(), unreadOnly);
		return ResponseEntity.ok(ApiResponse.success("Notifications retrieved successfully", notifications));
	}

	@Operation(summary = "Get the current user's unread notification count")
	@GetMapping("/unread-count")
	@RequiresSession
	public ResponseEntity<ApiResponse<NotificationUnreadCountResponse>> getUnreadCount(HttpServletRequest request) {
		LoginResponse user = sessionService.authenticatedUser(request.getSession(false));
		return ResponseEntity.ok(ApiResponse.success(
				"Unread notification count retrieved successfully",
				notificationService.unreadCountForUser(user.username())));
	}

	@Operation(summary = "Mark one of the current user's notifications as read")
	@PatchMapping("/{id}/read")
	@RequiresSession
	public ResponseEntity<ApiResponse<NotificationResponse>> markRead(
			@PathVariable Long id,
			HttpServletRequest request) {
		LoginResponse user = sessionService.authenticatedUser(request.getSession(false));
		NotificationResponse notification = notificationService.markRead(user.username(), id);
		return ResponseEntity.ok(ApiResponse.success("Notification marked as read", notification));
	}

	@Operation(summary = "Mark all of the current user's notifications as read")
	@PatchMapping("/read-all")
	@RequiresSession
	public ResponseEntity<ApiResponse<NotificationReadAllResponse>> markAllRead(HttpServletRequest request) {
		LoginResponse user = sessionService.authenticatedUser(request.getSession(false));
		return ResponseEntity.ok(ApiResponse.success(
				"All notifications marked as read",
				notificationService.markAllRead(user.username())));
	}
}