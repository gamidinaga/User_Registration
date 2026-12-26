package com.nt.user.service;

import java.time.Instant;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nt.common.exception.InvalidCredentialsException;
import com.nt.common.exception.SupportRequestNotFoundException;
import com.nt.user.dto.SupportReplyRequest;
import com.nt.user.dto.SupportRequestCreateRequest;
import com.nt.user.dto.SupportRequestMessageResponse;
import com.nt.user.dto.SupportRequestPageResponse;
import com.nt.user.dto.SupportRequestResponse;
import com.nt.user.dto.SupportRequestSummaryResponse;
import com.nt.user.entity.AccountNotificationType;
import com.nt.user.entity.SupportRequest;
import com.nt.user.entity.SupportRequestMessage;
import com.nt.user.entity.SupportRequestStatus;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserRegistration;
import com.nt.user.entity.UserRole;
import com.nt.user.event.AccountNotificationEvent;
import com.nt.user.repository.SupportRequestRepository;
import com.nt.user.repository.UserCredentialsRepository;

@Service
public class SupportRequestService {

	private static final int MAX_PAGE_SIZE = 50;
	private final SupportRequestRepository supportRequestRepository;
	private final UserCredentialsRepository userCredentialsRepository;
	private final ApplicationEventPublisher eventPublisher;
	private final AdminAuditLogService auditLogService;

	public SupportRequestService(
			SupportRequestRepository supportRequestRepository,
			UserCredentialsRepository userCredentialsRepository,
			ApplicationEventPublisher eventPublisher,
			AdminAuditLogService auditLogService) {
		this.supportRequestRepository = supportRequestRepository;
		this.userCredentialsRepository = userCredentialsRepository;
		this.eventPublisher = eventPublisher;
		this.auditLogService = auditLogService;
	}

	@Transactional
	public SupportRequestResponse create(String username, UserRole role, SupportRequestCreateRequest request) {
		UserRegistration account = findAccount(username);
		Instant now = Instant.now();
		SupportRequest supportRequest = new SupportRequest();
		supportRequest.setRequesterUserId(account.getId());
		supportRequest.setRequesterUsername(username);
		supportRequest.setSubject(request.subject().trim());
		supportRequest.setStatus(SupportRequestStatus.OPEN);
		supportRequest.setCreatedAt(now);
		supportRequest.setUpdatedAt(now);
		supportRequest.addMessage(newMessage(username, role, account.getId(), request.message()));
		return toResponse(supportRequestRepository.save(supportRequest));
	}

	@Transactional(readOnly = true)
	public SupportRequestPageResponse findForUser(String username, int page, int size) {
		Integer requesterUserId = findAccount(username).getId();
		Pageable pageable = pageRequest(page, size);
		return toPage(supportRequestRepository.findAllByRequesterUserIdOrderByUpdatedAtDescIdDesc(requesterUserId, pageable));
	}

	@Transactional(readOnly = true)
	public SupportRequestPageResponse findForAdmin(SupportRequestStatus status, int page, int size) {
		Pageable pageable = pageRequest(page, size);
		Page<SupportRequest> result = status == null
				? supportRequestRepository.findAllByOrderByUpdatedAtDescIdDesc(pageable)
				: supportRequestRepository.findByStatusOrderByUpdatedAtDescIdDesc(status, pageable);
		return toPage(result);
	}

	@Transactional(readOnly = true)
	public SupportRequestResponse findForUser(String username, long requestId) {
		Integer requesterUserId = findAccount(username).getId();
		return supportRequestRepository.findByIdAndRequesterUserId(requestId, requesterUserId)
				.map(this::toResponse)
				.orElseThrow(SupportRequestNotFoundException::new);
	}

	@Transactional(readOnly = true)
	public SupportRequestResponse findForAdmin(long requestId) {
		return supportRequestRepository.findById(requestId)
				.map(this::toResponse)
				.orElseThrow(SupportRequestNotFoundException::new);
	}

	@Transactional
	public SupportRequestResponse replyAsUser(
			String username,
			UserRole role,
			long requestId,
			SupportReplyRequest request) {
		Integer requesterUserId = findAccount(username).getId();
		SupportRequest supportRequest = findOwnedRequest(requestId, requesterUserId);
		if (supportRequest.getStatus() == SupportRequestStatus.CLOSED) {
			throw new IllegalArgumentException("This support request is closed and cannot receive replies");
		}
		supportRequest.addMessage(newMessage(username, role, requesterUserId, request.message()));
		if (supportRequest.getStatus() == SupportRequestStatus.WAITING_FOR_USER
				|| supportRequest.getStatus() == SupportRequestStatus.RESOLVED) {
			supportRequest.setStatus(SupportRequestStatus.OPEN);
		}
		supportRequest.setUpdatedAt(Instant.now());
		return toResponse(supportRequestRepository.save(supportRequest));
	}

	@Transactional
	public SupportRequestResponse replyAsAdmin(
			String actorUsername,
			UserRole role,
			long requestId,
			SupportReplyRequest request) {
		SupportRequest supportRequest = findAdminRequest(requestId);
		if (supportRequest.getStatus() == SupportRequestStatus.CLOSED) {
			throw new IllegalArgumentException("This support request is closed and cannot receive replies");
		}
		supportRequest.addMessage(newMessage(actorUsername, role, findAccountId(actorUsername), request.message()));
		supportRequest.setStatus(SupportRequestStatus.WAITING_FOR_USER);
		supportRequest.setUpdatedAt(Instant.now());
		supportRequestRepository.save(supportRequest);
		notifyRequester(supportRequest);
		auditLogService.recordAction(actorUsername, supportRequest.getRequesterUserId(),
				supportRequest.getRequesterUsername(), "SUPPORT_REQUEST", requestId,
				"SUPPORT_REPLY", "Administrator replied to a support request.");
		return toResponse(supportRequest);
	}

	@Transactional
	public SupportRequestResponse updateStatus(
			String actorUsername,
			long requestId,
			SupportRequestStatus nextStatus) {
		SupportRequest supportRequest = findAdminRequest(requestId);
		SupportRequestStatus currentStatus = supportRequest.getStatus();
		if (!currentStatus.canTransitionTo(nextStatus)) {
			throw new IllegalArgumentException("The support request cannot transition from " + currentStatus + " to " + nextStatus);
		}
		if (currentStatus == nextStatus) {
			return toResponse(supportRequest);
		}
		supportRequest.setStatus(nextStatus);
		supportRequest.setUpdatedAt(Instant.now());
		supportRequestRepository.save(supportRequest);
		notifyRequester(supportRequest);
		auditLogService.recordAction(actorUsername, supportRequest.getRequesterUserId(),
				supportRequest.getRequesterUsername(), "SUPPORT_REQUEST", requestId,
				"SUPPORT_STATUS_CHANGED", "Status changed to " + nextStatus + ".");
		return toResponse(supportRequest);
	}

	@Transactional
	public void deleteRequestsForAccount(int userId) {
		supportRequestRepository.deleteAllByRequesterUserId(userId);
	}

	private UserRegistration findAccount(String username) {
		return userCredentialsRepository.findByUsernameIgnoreCase(username)
				.map(UserCredentials::getUserRegistration)
				.orElseThrow(InvalidCredentialsException::new);
	}

	private Integer findAccountId(String username) {
		return userCredentialsRepository.findByUsernameIgnoreCase(username)
				.map(UserCredentials::getUserRegistration)
				.map(UserRegistration::getId)
				.orElse(null);
	}

	private SupportRequest findOwnedRequest(long requestId, int requesterUserId) {
		return supportRequestRepository.findByIdAndRequesterUserId(requestId, requesterUserId)
				.orElseThrow(SupportRequestNotFoundException::new);
	}

	private SupportRequest findAdminRequest(long requestId) {
		return supportRequestRepository.findById(requestId)
				.orElseThrow(SupportRequestNotFoundException::new);
	}

	private SupportRequestMessage newMessage(String username, UserRole role, Integer userId, String message) {
		SupportRequestMessage reply = new SupportRequestMessage();
		reply.setAuthorUserId(userId);
		reply.setAuthorUsername(username);
		reply.setAuthorRole(role);
		reply.setMessage(message.trim());
		reply.setCreatedAt(Instant.now());
		return reply;
	}

	private void notifyRequester(SupportRequest supportRequest) {
		eventPublisher.publishEvent(new AccountNotificationEvent(
				supportRequest.getRequesterUserId(), AccountNotificationType.SUPPORT_REQUEST_UPDATED));
	}

	private Pageable pageRequest(int page, int size) {
		return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
	}

	private SupportRequestPageResponse toPage(Page<SupportRequest> page) {
		List<SupportRequestSummaryResponse> requests = page.getContent().stream()
				.map(request -> new SupportRequestSummaryResponse(
						request.getId(),
						request.getRequesterUsername(),
						request.getSubject(),
						request.getStatus(),
						request.getCreatedAt(),
						request.getUpdatedAt()))
				.toList();
		return new SupportRequestPageResponse(requests, page.getNumber(), page.getSize(),
				page.getTotalElements(), page.getTotalPages());
	}

	private SupportRequestResponse toResponse(SupportRequest request) {
		List<SupportRequestMessageResponse> messages = request.getMessages().stream()
				.map(message -> new SupportRequestMessageResponse(
						message.getId(),
						message.getAuthorUsername(),
						message.getAuthorRole(),
						message.getMessage(),
						message.getCreatedAt()))
				.toList();
		return new SupportRequestResponse(request.getId(), request.getRequesterUsername(), request.getSubject(),
				request.getStatus(), request.getCreatedAt(), request.getUpdatedAt(), messages);
	}
}