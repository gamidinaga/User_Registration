package com.nt.user.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nt.user.dto.UserSessionHistoryResponse;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserSessionHistory;
import com.nt.user.entity.UserSessionHistoryStatus;
import com.nt.user.repository.UserCredentialsRepository;
import com.nt.user.repository.UserSessionHistoryRepository;

@Service
public class UserSessionHistoryService {

	private final UserSessionHistoryRepository sessionHistoryRepository;
	private final UserCredentialsRepository userCredentialsRepository;

	public UserSessionHistoryService(
			UserSessionHistoryRepository sessionHistoryRepository,
			UserCredentialsRepository userCredentialsRepository) {
		this.sessionHistoryRepository = sessionHistoryRepository;
		this.userCredentialsRepository = userCredentialsRepository;
	}

	@Transactional
	public Long startSession(String username) {
		Instant now = Instant.now();
		UserSessionHistory history = new UserSessionHistory();
		history.setUserId(findUserId(username));
		history.setUsername(username);
		history.setStatus(UserSessionHistoryStatus.ACTIVE);
		history.setStartedAt(now);
		history.setLastActivityAt(now);
		return sessionHistoryRepository.save(history).getId();
	}

	@Transactional
	public void updateLastActivity(Long historyId) {
		if (historyId == null) {
			return;
		}
		sessionHistoryRepository.findById(historyId)
				.filter(history -> history.getStatus() == UserSessionHistoryStatus.ACTIVE)
				.ifPresent(history -> {
					history.setLastActivityAt(Instant.now());
					sessionHistoryRepository.save(history);
				});
	}

	@Transactional
	public void endSession(Long historyId, UserSessionHistoryStatus status) {
		if (historyId == null || status == null || status == UserSessionHistoryStatus.ACTIVE) {
			return;
		}
		sessionHistoryRepository.findById(historyId)
				.filter(history -> history.getStatus() == UserSessionHistoryStatus.ACTIVE)
				.ifPresent(history -> {
					history.setStatus(status);
					history.setEndedAt(Instant.now());
					sessionHistoryRepository.save(history);
				});
	}

	@Transactional(readOnly = true)
	public List<UserSessionHistoryResponse> findForUser(String username, Long currentHistoryId) {
		Integer userId = findUserId(username);
		List<UserSessionHistory> history = userId == null
				? sessionHistoryRepository.findTop25ByUsernameIgnoreCaseOrderByStartedAtDesc(username)
				: sessionHistoryRepository.findTop25ByUserIdOrderByStartedAtDesc(userId);
		return toResponses(history, currentHistoryId);
	}

	@Transactional(readOnly = true)
	public List<UserSessionHistoryResponse> findForAccount(int userId) {
		return toResponses(sessionHistoryRepository.findTop25ByUserIdOrderByStartedAtDesc(userId), null);
	}

	@Transactional(readOnly = true)
	public boolean isOwnedBy(String username, Long historyId) {
		Integer userId = findUserId(username);
		Optional<UserSessionHistory> history = userId == null
				? sessionHistoryRepository.findByIdAndUsernameIgnoreCase(historyId, username)
				: sessionHistoryRepository.findByIdAndUserId(historyId, userId);
		return history.isPresent();
	}

	private Integer findUserId(String username) {
		return userCredentialsRepository.findByUsernameIgnoreCase(username)
				.map(UserCredentials::getUserRegistration)
				.map(user -> user.getId())
				.orElse(null);
	}

	private List<UserSessionHistoryResponse> toResponses(List<UserSessionHistory> history, Long currentHistoryId) {
		return history.stream()
				.map(entry -> new UserSessionHistoryResponse(
						entry.getId(),
						entry.getStartedAt(),
						entry.getLastActivityAt(),
						entry.getEndedAt(),
						entry.getStatus(),
						entry.getId().equals(currentHistoryId)))
				.toList();
	}
}