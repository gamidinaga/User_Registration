package com.nt.user.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.nt.common.response.ApiResponse;
import com.nt.user.dto.AdminAuditLogPageResponse;
import com.nt.user.entity.UserRole;
import com.nt.user.service.AdminAuditLogService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/admin/audit-logs")
@Tag(name = "Admin Audit Log API", description = "Review account administration history")
public class AdminAuditLogRestController {

	private final AdminAuditLogService auditLogService;

	public AdminAuditLogRestController(AdminAuditLogService auditLogService) {
		this.auditLogService = auditLogService;
	}

	@Operation(summary = "Get paginated account audit records")
	@GetMapping
	@RequiresSession
	@RequiresRole(UserRole.ADMIN)
	public ResponseEntity<ApiResponse<AdminAuditLogPageResponse>> getAuditLogs(
			@RequestParam(required = false) Integer targetUserId,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		if (page < 0 || size < 1 || size > 50 || (targetUserId != null && targetUserId < 1)) {
			return ResponseEntity.status(HttpStatus.BAD_REQUEST)
					.body(ApiResponse.failure("Audit filters are invalid"));
		}
		return ResponseEntity.ok(ApiResponse.success(
				"Audit records retrieved successfully",
				auditLogService.findRecent(targetUserId, page, size)));
	}
}