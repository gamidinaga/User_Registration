package com.nt.user.service;

import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nt.common.exception.InvalidCredentialsException;
import com.nt.user.dto.UserPreferencesResponse;
import com.nt.user.dto.UserPreferencesUpdateRequest;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserPreferences;
import com.nt.user.entity.UserRegistration;
import com.nt.user.repository.UserCredentialsRepository;
import com.nt.user.repository.UserPreferencesRepository;

@Service
public class UserPreferencesService {

	private static final UserPreferencesResponse DEFAULT_PREFERENCES = new UserPreferencesResponse(true, false);
	private final UserPreferencesRepository preferencesRepository;
	private final UserCredentialsRepository userCredentialsRepository;

	public UserPreferencesService(
			UserPreferencesRepository preferencesRepository,
			UserCredentialsRepository userCredentialsRepository) {
		this.preferencesRepository = preferencesRepository;
		this.userCredentialsRepository = userCredentialsRepository;
	}

	@Transactional(readOnly = true)
	public UserPreferencesResponse findForUser(String username) {
		int userId = findAccountId(username);
		return preferencesRepository.findById(userId)
				.map(this::toResponse)
				.orElse(DEFAULT_PREFERENCES);
	}

	@Transactional
	public UserPreferencesResponse updateForUser(String username, UserPreferencesUpdateRequest request) {
		int userId = findAccountId(username);
		UserPreferences preferences = preferencesRepository.findById(userId).orElseGet(() -> {
			UserPreferences created = new UserPreferences();
			created.setUserId(userId);
			return created;
		});
		preferences.setShowUnreadBadge(request.showUnreadBadge());
		preferences.setCompactLayout(request.compactLayout());
		preferences.setUpdatedAt(Instant.now());
		return toResponse(preferencesRepository.save(preferences));
	}

	@Transactional
	public void deleteForAccount(int userId) {
		preferencesRepository.findById(userId).ifPresent(preferencesRepository::delete);
	}

	private int findAccountId(String username) {
		return userCredentialsRepository.findByUsernameIgnoreCase(username)
				.map(UserCredentials::getUserRegistration)
				.map(UserRegistration::getId)
				.orElseThrow(InvalidCredentialsException::new);
	}

	private UserPreferencesResponse toResponse(UserPreferences preferences) {
		return new UserPreferencesResponse(preferences.isShowUnreadBadge(), preferences.isCompactLayout());
	}
}