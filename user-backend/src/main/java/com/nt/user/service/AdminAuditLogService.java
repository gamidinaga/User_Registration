package com.nt.user.service;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nt.user.dto.AdminAuditLogPageResponse;
import com.nt.user.dto.AdminAuditLogResponse;
import com.nt.user.entity.AdminAuditLogEntry;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserRegistration;
import com.nt.user.repository.AdminAuditLogRepository;
import com.nt.user.repository.UserCredentialsRepository;

@Service
public class AdminAuditLogService {

	private static final int MAX_PAGE_SIZE = 50;
	private final AdminAuditLogRepository auditLogRepository;
	private final UserCredentialsRepository userCredentialsRepository;

	public AdminAuditLogService(
			AdminAuditLogRepository auditLogRepository,
			UserCredentialsRepository userCredentialsRepository) {
		this.auditLogRepository = auditLogRepository;
		this.userCredentialsRepository = userCredentialsRepository;
	}

	@Transactional
	public void recordUserAction(String actorUsername, UserRegistration target, String action, String summary) {
		recordUserAction(actorUsername, findActorUserId(actorUsername), target, action, summary);
	}

	@Transactional
	public void recordUserAction(
			String actorUsername,
			Integer actorUserId,
			UserRegistration target,
			String action,
			String summary) {
		String targetUsername = target.getUserCredentials() == null
				? null
				: target.getUserCredentials().getUsername();
		recordAction(actorUsername, actorUserId, target.getId(), targetUsername,
				"USER", (long) target.getId(), action, summary);
	}

	@Transactional
	public void recordAction(
			String actorUsername,
			Integer targetUserId,
			String targetUsername,
			String targetType,
			Long targetId,
			String action,
			String summary) {
		recordAction(actorUsername, findActorUserId(actorUsername), targetUserId,
				targetUsername, targetType, targetId, action, summary);
	}

	private void recordAction(
			String actorUsername,
			Integer actorUserId,
			Integer targetUserId,
			String targetUsername,
			String targetType,
			Long targetId,
			String action,
			String summary) {
		AdminAuditLogEntry entry = new AdminAuditLogEntry();
		entry.setActorUserId(actorUserId);
		entry.setActorUsername(actorUsername);
		entry.setTargetUserId(targetUserId);
		entry.setTargetUsername(targetUsername);
		entry.setTargetType(targetType);
		entry.setTargetId(targetId);
		entry.setAction(action);
		entry.setSummary(summary);
		entry.setOccurredAt(Instant.now());
		auditLogRepository.save(entry);
	}

	@Transactional(readOnly = true)
	public AdminAuditLogPageResponse findRecent(Integer targetUserId, int page, int size) {
		int pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
		Pageable pageable = PageRequest.of(Math.max(page, 0), pageSize);
		Page<AdminAuditLogEntry> result = targetUserId == null
				? auditLogRepository.findAllByOrderByOccurredAtDescIdDesc(pageable)
				: auditLogRepository.findByTargetUserIdOrderByOccurredAtDescIdDesc(targetUserId, pageable);
		List<AdminAuditLogResponse> entries = result.getContent().stream()
				.map(entry -> new AdminAuditLogResponse(
						entry.getId(),
						entry.getActorUsername(),
						entry.getAction(),
						entry.getTargetType(),
						entry.getTargetId(),
						entry.getTargetUserId(),
						entry.getTargetUsername(),
						entry.getSummary(),
						entry.getOccurredAt()))
				.toList();
		return new AdminAuditLogPageResponse(entries, result.getNumber(), result.getSize(),
				result.getTotalElements(), result.getTotalPages());
	}

	public Integer findActorUserId(String actorUsername) {
		return userCredentialsRepository.findByUsernameIgnoreCase(actorUsername)
				.map(UserCredentials::getUserRegistration)
				.map(user -> user.getId())
				.orElse(null);
	}
}