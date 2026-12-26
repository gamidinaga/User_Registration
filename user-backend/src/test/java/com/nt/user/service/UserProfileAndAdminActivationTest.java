package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.nt.common.exception.RegistrationValidationException;
import com.nt.user.dto.UserProfileUpdateRequest;
import com.nt.user.dto.UserRegistrationDto;
import com.nt.user.entity.AccountNotificationType;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserRegistration;
import com.nt.user.entity.UserRole;
import com.nt.user.entity.UserStatus;
import com.nt.user.event.AccountNotificationEvent;
import com.nt.user.repository.CountryRepository;
import com.nt.user.repository.StateRepository;
import com.nt.user.repository.UserCredentialsRepository;
import com.nt.user.repository.UserRegistrationRepository;

@ExtendWith(MockitoExtension.class)
class UserProfileAndAdminActivationTest {

	@Mock
	private UserRegistrationRepository userRegistrationRepository;
	@Mock
	private CountryRepository countryRepository;
	@Mock
	private StateRepository stateRepository;
	@Mock
	private UserCredentialsRepository userCredentialsRepository;
	@Mock
	private ApplicationEventPublisher eventPublisher;
	@Mock
	private AdminAuditLogService auditLogService;
	@Mock
	private SupportRequestService supportRequestService;
	@Mock
	private UserPreferencesService userPreferencesService;

	@InjectMocks
	private UserRegistrationServiceImpl service;

	@Test
	void updatesOnlyUniqueProfileFieldsAndReturnsCurrentStatus() {
		UserRegistration registration = registrationWithCredentials(UserStatus.ACTIVE);
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo"))
				.thenReturn(Optional.of(registration.getUserCredentials()));
		when(auditLogService.findActorUserId("TaylorDemo")).thenReturn(null);
		when(userCredentialsRepository.existsByUsernameIgnoreCaseAndIdNot("TaylorUpdated", 3)).thenReturn(false);
		when(userRegistrationRepository.existsByEmailIgnoreCaseAndIdNot("new@example.com", 7)).thenReturn(false);
		when(userRegistrationRepository.findById(7)).thenReturn(Optional.of(registration));

		UserRegistrationDto updated = service.updateCurrentUserProfile("TaylorDemo",
				new UserProfileUpdateRequest("TaylorUpdated", "new@example.com", "+1 555 0100"));

		assertEquals("TaylorUpdated", registration.getUserCredentials().getUsername());
		assertEquals("new@example.com", registration.getEmail());
		assertEquals("+1 555 0100", registration.getPhone());
		assertEquals("Taylor", registration.getFirstName());
		assertEquals("Keep this address", registration.getAddress());
		assertEquals("TaylorUpdated", updated.getUsername());
		assertEquals("new@example.com", updated.getEmail());
		assertEquals("ACTIVE", updated.getUserStatus());
		verify(userCredentialsRepository).save(registration.getUserCredentials());
		verify(userRegistrationRepository).save(registration);
		verify(eventPublisher).publishEvent(new AccountNotificationEvent(7, AccountNotificationType.PROFILE_UPDATED));
		verify(auditLogService).recordUserAction(
				"TaylorDemo", null, registration, "PROFILE_UPDATED", "Changed fields: username, email, phone.");
	}

	@Test
	void rejectsDuplicateUsernameAndEmailWithoutUpdatingProfile() {
		UserRegistration registration = registrationWithCredentials(UserStatus.ACTIVE);
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo"))
				.thenReturn(Optional.of(registration.getUserCredentials()));
		when(userCredentialsRepository.existsByUsernameIgnoreCaseAndIdNot("OtherUser", 3)).thenReturn(true);
		when(userRegistrationRepository.existsByEmailIgnoreCaseAndIdNot("other@example.com", 7)).thenReturn(true);

		RegistrationValidationException exception = assertThrows(RegistrationValidationException.class,
				() -> service.updateCurrentUserProfile("TaylorDemo",
						new UserProfileUpdateRequest("OtherUser", "other@example.com", "+1 555 0100")));

		assertEquals("This username is already in use", exception.getFieldErrors().get("username"));
		assertEquals("This email address is already in use", exception.getFieldErrors().get("email"));
		assertEquals("TaylorDemo", registration.getUserCredentials().getUsername());
		assertEquals("person@example.com", registration.getEmail());
		verifyNoInteractions(countryRepository, stateRepository, eventPublisher, auditLogService);
	}

	@Test
	void allowsOmittedOptionalPhoneNumberDuringProfileUpdate() {
		UserRegistration registration = registrationWithCredentials(UserStatus.ACTIVE);
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo"))
				.thenReturn(Optional.of(registration.getUserCredentials()));
		when(userCredentialsRepository.existsByUsernameIgnoreCaseAndIdNot("TaylorDemo", 3)).thenReturn(false);
		when(userRegistrationRepository.existsByEmailIgnoreCaseAndIdNot("person@example.com", 7)).thenReturn(false);
		when(userRegistrationRepository.findById(7)).thenReturn(Optional.of(registration));

		service.updateCurrentUserProfile("TaylorDemo",
				new UserProfileUpdateRequest("TaylorDemo", "person@example.com", null));

		assertNull(registration.getPhone());
	}

	@Test
	void adminActivationActivatesCreatedAccountAndClearsActivationCode() {
		UserRegistration registration = registrationWithCredentials(UserStatus.CREATED);
		UserCredentials credentials = registration.getUserCredentials();
		credentials.setAuthValue("activation-code-hash");
		credentials.setVerificationCodeExpiresAt(new Date(System.currentTimeMillis() + 60_000));
		credentials.setVerificationAttempts(2);
		when(userRegistrationRepository.findById(7)).thenReturn(Optional.of(registration));

		String message = service.adminActivateUser(7);

		assertEquals("User account (ID: 7) has been activated by an administrator.", message);
		assertEquals(UserStatus.ACTIVE, credentials.getUserStatus());
		assertEquals("", credentials.getAuthValue());
		assertNull(credentials.getVerificationCodeExpiresAt());
		assertEquals(0, credentials.getVerificationAttempts());
		assertNotNull(credentials.getUserActivationDate());
		verify(userRegistrationRepository).save(registration);
		verify(eventPublisher).publishEvent(new AccountNotificationEvent(7, AccountNotificationType.ACCOUNT_ACTIVATED));
		verify(auditLogService).recordUserAction(
				"SYSTEM", registration, "ACCOUNT_ACTIVATED", "Account activated by an administrator.");
	}

	@Test
	void adminActivationDoesNotChangeAnAlreadyActiveAccount() {
		UserRegistration registration = registrationWithCredentials(UserStatus.ACTIVE);
		registration.getUserCredentials().setAuthValue("activation-code-hash");
		when(userRegistrationRepository.findById(7)).thenReturn(Optional.of(registration));

		assertThrows(IllegalArgumentException.class, () -> service.adminActivateUser(7));

		assertEquals("activation-code-hash", registration.getUserCredentials().getAuthValue());
		verifyNoInteractions(eventPublisher);
		verifyNoInteractions(auditLogService);
	}

	@Test
	void deletionWritesAnAuditSnapshotBeforeRemovingTheUser() {
		UserRegistration registration = registrationWithCredentials(UserStatus.ACTIVE);
		when(userRegistrationRepository.findById(7)).thenReturn(Optional.of(registration));

		service.deleteUserById(7, "AdminDemo");

		verify(auditLogService).recordUserAction(
				"AdminDemo", registration, "USER_DELETED", "Account removed by an administrator.");
		verify(supportRequestService).deleteRequestsForAccount(7);
		verify(userPreferencesService).deleteForAccount(7);
		verify(userRegistrationRepository).deleteById(7);
	}

	@Test
	void allUsersIncludeStatusForAdminActivationDisplay() {
		UserRegistration registration = registrationWithCredentials(UserStatus.CREATED);
		when(userRegistrationRepository.findAll()).thenReturn(List.of(registration));

		List<UserRegistrationDto> users = service.getAllUsers();

		assertEquals(1, users.size());
		assertEquals("CREATED", users.get(0).getUserStatus());
	}

	private UserRegistration registrationWithCredentials(UserStatus status) {
		UserRegistration registration = new UserRegistration();
		registration.setId(7);
		registration.setFirstName("Taylor");
		registration.setLastName("Demo");
		registration.setDob(Date.from(Instant.parse("2000-01-01T00:00:00Z")));
		registration.setEmail("person@example.com");
		registration.setPhone("+1 555 0199");
		registration.setAddress("Keep this address");

		UserCredentials credentials = new UserCredentials();
		credentials.setId(3);
		credentials.setUsername("TaylorDemo");
		credentials.setUserStatus(status);
		credentials.setRole(UserRole.USER);
		credentials.setUserRegistration(registration);
		registration.setUserCredentials(credentials);
		return registration;
	}
}