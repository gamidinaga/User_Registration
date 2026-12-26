package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.Optional;
import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.nt.common.exception.InvalidCredentialsException;
import com.nt.common.utils.EmailUtility;
import com.nt.user.dto.PasswordChangeRequest;
import com.nt.user.dto.PasswordResetConfirmRequest;
import com.nt.user.dto.PasswordResetRequest;
import com.nt.user.entity.AccountNotificationType;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserRegistration;
import com.nt.user.entity.UserStatus;
import com.nt.user.event.AccountNotificationEvent;
import com.nt.user.repository.UserCredentialsRepository;

@ExtendWith(MockitoExtension.class)
class AuthenticationPasswordFlowTest {

	@Mock
	private UserCredentialsRepository userCredentialsRepository;
	@Mock
	private PasswordEncoder passwordEncoder;
	@Mock
	private ApplicationEventPublisher eventPublisher;

	private AuthenticationService authenticationService;
	private UserCredentials credentials;
	private UserRegistration registration;

	@BeforeEach
	void setUp() {
		authenticationService = new AuthenticationService(userCredentialsRepository, passwordEncoder, "", "", "");
		ReflectionTestUtils.setField(authenticationService, "eventPublisher", eventPublisher);
		registration = new UserRegistration();
		registration.setId(7);
		registration.setEmail("person@example.com");
		registration.setFirstName("Taylor");
		registration.setLastName("Demo");
		credentials = new UserCredentials();
		credentials.setId(3);
		credentials.setUsername("TaylorDemo");
		credentials.setPassword("current-hash");
		credentials.setAuthValue("activation-hash");
		credentials.setVerificationCodeExpiresAt(new Date(System.currentTimeMillis() + 60_000));
		credentials.setUserStatus(UserStatus.ACTIVE);
		credentials.setUserRegistration(registration);
		registration.setUserCredentials(credentials);
	}

	@Test
	void changesPasswordOnlyAfterCheckingCurrentPasswordAndStoresAnEncodedValue() {
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo")).thenReturn(Optional.of(credentials));
		when(passwordEncoder.matches("old-password", "current-hash")).thenReturn(true);
		when(passwordEncoder.encode("new-password")).thenReturn("new-password-hash");

		authenticationService.changePassword("TaylorDemo", new PasswordChangeRequest("old-password", "new-password"));

		assertEquals("new-password-hash", credentials.getPassword());
		assertNotNull(credentials.getUserUpdatedDate());
		verify(userCredentialsRepository).save(credentials);
		verify(eventPublisher).publishEvent(new AccountNotificationEvent(7, AccountNotificationType.PASSWORD_CHANGED));
	}

	@Test
	void rejectsIncorrectCurrentPasswordWithoutSaving() {
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo")).thenReturn(Optional.of(credentials));
		when(passwordEncoder.matches("wrong-password", "current-hash")).thenReturn(false);

		assertThrows(InvalidCredentialsException.class, () -> authenticationService.changePassword(
				"TaylorDemo", new PasswordChangeRequest("wrong-password", "new-password")));

		assertEquals("current-hash", credentials.getPassword());
		verifyNoInteractions(eventPublisher);
	}

	@Test
	void resetRequestStoresAnIndependentHashedCodeWithExpiry() {
		when(userCredentialsRepository.findByUserRegistration_EmailIgnoreCase("person@example.com"))
				.thenReturn(Optional.of(credentials));
		when(passwordEncoder.encode(anyString())).thenReturn("reset-code-hash");
		try (MockedStatic<EmailUtility> emailUtility = mockStatic(EmailUtility.class)) {
			authenticationService.requestPasswordReset(new PasswordResetRequest("person@example.com"));
			emailUtility.verify(() -> EmailUtility.sendPasswordResetEmail(
					eq(registration), argThat(code -> code.matches("\\d{8}")), eq(Duration.ofMinutes(10))));
		}

		assertEquals("reset-code-hash", credentials.getPasswordResetCodeHash());
		assertNotNull(credentials.getPasswordResetCodeExpiresAt());
		assertEquals("activation-hash", credentials.getAuthValue());
		assertNotNull(credentials.getVerificationCodeExpiresAt());
		assertEquals(0, credentials.getPasswordResetAttempts());
		verify(userCredentialsRepository).save(credentials);
	}

	@Test
	void successfulResetChangesPasswordAndConsumesCode() {
		credentials.setPasswordResetCodeHash("reset-code-hash");
		credentials.setPasswordResetCodeExpiresAt(new Date(System.currentTimeMillis() + 60_000));
		when(userCredentialsRepository.findByUserRegistration_EmailIgnoreCase("person@example.com"))
				.thenReturn(Optional.of(credentials));
		when(passwordEncoder.matches("00123456", "reset-code-hash")).thenReturn(true);
		when(passwordEncoder.encode("new-password")).thenReturn("new-password-hash");

		authenticationService.confirmPasswordReset(
				new PasswordResetConfirmRequest("person@example.com", "00123456", "new-password"));

		assertEquals("new-password-hash", credentials.getPassword());
		assertNull(credentials.getPasswordResetCodeHash());
		assertNull(credentials.getPasswordResetCodeExpiresAt());
		assertEquals(0, credentials.getPasswordResetAttempts());
		assertEquals("activation-hash", credentials.getAuthValue());
		verify(userCredentialsRepository).save(credentials);
		verify(eventPublisher).publishEvent(new AccountNotificationEvent(7, AccountNotificationType.PASSWORD_RESET));
	}

	@Test
	void fifthWrongAttemptLocksAndConsumesResetCode() {
		credentials.setPasswordResetCodeHash("reset-code-hash");
		credentials.setPasswordResetCodeExpiresAt(new Date(System.currentTimeMillis() + 60_000));
		credentials.setPasswordResetAttempts(4);
		when(userCredentialsRepository.findByUserRegistration_EmailIgnoreCase("person@example.com"))
				.thenReturn(Optional.of(credentials));
		when(passwordEncoder.matches("87654321", "reset-code-hash")).thenReturn(false);

		assertThrows(IllegalArgumentException.class, () -> authenticationService.confirmPasswordReset(
				new PasswordResetConfirmRequest("person@example.com", "87654321", "new-password")));

		assertEquals(5, credentials.getPasswordResetAttempts());
		assertNull(credentials.getPasswordResetCodeHash());
		assertNull(credentials.getPasswordResetCodeExpiresAt());
		verify(userCredentialsRepository).save(credentials);
		verifyNoInteractions(eventPublisher);
	}

	@Test
	void expiredResetCodeIsRejectedAndClearedWithoutPasswordCheck() {
		credentials.setPasswordResetCodeHash("reset-code-hash");
		credentials.setPasswordResetCodeExpiresAt(new Date(System.currentTimeMillis() - 1_000));
		when(userCredentialsRepository.findByUserRegistration_EmailIgnoreCase("person@example.com"))
				.thenReturn(Optional.of(credentials));

		IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
				() -> authenticationService.confirmPasswordReset(
						new PasswordResetConfirmRequest("person@example.com", "00123456", "new-password")));

		assertEquals("Invalid or expired password reset code", exception.getMessage());
		assertNull(credentials.getPasswordResetCodeHash());
		assertNull(credentials.getPasswordResetCodeExpiresAt());
		verify(userCredentialsRepository).save(credentials);
	}

	@Test
	void resetRequestsForUnknownEmailsDoNotPersistCodes() {
		when(userCredentialsRepository.findByUserRegistration_EmailIgnoreCase("unknown@example.com"))
				.thenReturn(Optional.empty());
		try (MockedStatic<EmailUtility> emailUtility = mockStatic(EmailUtility.class)) {
			authenticationService.requestPasswordReset(new PasswordResetRequest("unknown@example.com"));
			emailUtility.verifyNoInteractions();
		}

		assertNull(credentials.getPasswordResetCodeHash());
	}
}