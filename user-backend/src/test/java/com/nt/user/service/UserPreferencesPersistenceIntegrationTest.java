package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.Date;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.nt.user.dto.UserPreferencesUpdateRequest;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserRegistration;
import com.nt.user.repository.UserCredentialsRepository;
import com.nt.user.repository.UserPreferencesRepository;
import com.nt.user.repository.UserRegistrationRepository;

@DataJpaTest
@Import(UserPreferencesService.class)
class UserPreferencesPersistenceIntegrationTest {

	@Autowired
	private UserPreferencesService preferencesService;
	@Autowired
	private UserRegistrationRepository userRegistrationRepository;
	@Autowired
	private UserCredentialsRepository userCredentialsRepository;
	@Autowired
	private UserPreferencesRepository preferencesRepository;

	@Test
	void preferencesUseDefaultsPersistPerAccountAndDoNotLeak() {
		createUser("TaylorDemo", "taylor@example.com");
		createUser("MorganDemo", "morgan@example.com");

		assertEquals(true, preferencesService.findForUser("TaylorDemo").showUnreadBadge());
		assertEquals(false, preferencesService.findForUser("TaylorDemo").compactLayout());
		assertEquals(new com.nt.user.dto.UserPreferencesResponse(false, true),
				preferencesService.updateForUser("TaylorDemo", new UserPreferencesUpdateRequest(false, true)));
		assertEquals(new com.nt.user.dto.UserPreferencesResponse(false, true), preferencesService.findForUser("TaylorDemo"));
		assertEquals(new com.nt.user.dto.UserPreferencesResponse(true, false), preferencesService.findForUser("MorganDemo"));
		assertEquals(1, preferencesRepository.count());
	}

	private void createUser(String username, String email) {
		UserRegistration registration = new UserRegistration();
		registration.setFirstName(username);
		registration.setLastName("Test");
		registration.setDob(Date.from(Instant.parse("2000-01-01T00:00:00Z")));
		registration.setEmail(email);
		registration = userRegistrationRepository.saveAndFlush(registration);

		UserCredentials credentials = new UserCredentials();
		credentials.setUsername(username);
		credentials.setPassword("test-hash");
		credentials.setAuthValue("");
		credentials.setUserStatus(com.nt.user.entity.UserStatus.ACTIVE);
		credentials.setUserRegistration(registration);
		userCredentialsRepository.saveAndFlush(credentials);
	}
}