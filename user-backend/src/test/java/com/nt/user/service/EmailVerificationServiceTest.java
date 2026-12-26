package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.nt.user.entity.AccountNotificationType;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserRegistration;
import com.nt.user.entity.UserStatus;
import com.nt.user.event.AccountNotificationEvent;
import com.nt.user.repository.CountryRepository;
import com.nt.user.repository.StateRepository;
import com.nt.user.repository.UserCredentialsRepository;
import com.nt.user.repository.UserRegistrationRepository;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

	@Mock
	private UserRegistrationRepository userRegistrationRepository;
	@Mock
	private CountryRepository countryRepository;
	@Mock
	private StateRepository stateRepository;
	@Mock
	private UserCredentialsRepository userCredentialsRepository;
	@Mock
	private PasswordEncoder passwordEncoder;
	@Mock
	private ApplicationEventPublisher eventPublisher;

	@InjectMocks
	private UserRegistrationServiceImpl service;

	@Test
	void activatesAccountAndConsumesValidVerificationCode() {
		UserRegistration registration = registrationWithCodeExpiry(new Date(System.currentTimeMillis() + 60_000));
		when(userRegistrationRepository.findByEmailIgnoreCase("person@example.com"))
				.thenReturn(Optional.of(registration));
		when(passwordEncoder.matches("00123456", "hashed-code")).thenReturn(true);

		String message = service.verifyEmail("person@example.com", "00123456");

		assertEquals("Email verified. Your account is ready to log in.", message);
		assertEquals(UserStatus.ACTIVE, registration.getUserCredentials().getUserStatus());
		assertEquals("", registration.getUserCredentials().getAuthValue());
		assertEquals(0, registration.getUserCredentials().getVerificationAttempts());
		verify(userRegistrationRepository).save(registration);
		verify(eventPublisher).publishEvent(new AccountNotificationEvent(7, AccountNotificationType.EMAIL_VERIFIED));
	}

	@Test
	void rejectsIncorrectCodeAndPersistsAttemptCount() {
		UserRegistration registration = registrationWithCodeExpiry(new Date(System.currentTimeMillis() + 60_000));
		when(userRegistrationRepository.findByEmailIgnoreCase("person@example.com"))
				.thenReturn(Optional.of(registration));
		when(passwordEncoder.matches("87654321", "hashed-code")).thenReturn(false);

		IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
				() -> service.verifyEmail("person@example.com", "87654321"));

		assertEquals("Invalid or expired verification code.", error.getMessage());
		assertEquals(1, registration.getUserCredentials().getVerificationAttempts());
		verify(userRegistrationRepository).save(registration);
		verifyNoInteractions(eventPublisher);
	}

	@Test
	void expiresCodeAfterMaximumIncorrectAttempts() {
		UserRegistration registration = registrationWithCodeExpiry(new Date(System.currentTimeMillis() + 60_000));
		registration.getUserCredentials().setVerificationAttempts(4);
		when(userRegistrationRepository.findByEmailIgnoreCase("person@example.com"))
				.thenReturn(Optional.of(registration));
		when(passwordEncoder.matches("87654321", "hashed-code")).thenReturn(false);

		assertThrows(IllegalArgumentException.class, () -> service.verifyEmail("person@example.com", "87654321"));

		assertFalse(registration.getUserCredentials().getVerificationCodeExpiresAt().after(new Date()));
		verify(userRegistrationRepository).save(registration);
		verifyNoInteractions(eventPublisher);
	}

	@Test
	void rejectsExpiredCodeWithoutCheckingTheHash() {
		UserRegistration registration = registrationWithCodeExpiry(new Date(System.currentTimeMillis() - 1_000));
		when(userRegistrationRepository.findByEmailIgnoreCase("person@example.com"))
				.thenReturn(Optional.of(registration));

		assertThrows(IllegalArgumentException.class, () -> service.verifyEmail("person@example.com", "00123456"));

		verifyNoInteractions(passwordEncoder);
	}

	private UserRegistration registrationWithCodeExpiry(Date expiresAt) {
		UserCredentials credentials = new UserCredentials();
		credentials.setUsername("TaylorDemo");
		credentials.setUserStatus(UserStatus.CREATED);
		credentials.setAuthValue("hashed-code");
		credentials.setVerificationCodeExpiresAt(expiresAt);

		UserRegistration registration = new UserRegistration();
		registration.setId(7);
		registration.setEmail("person@example.com");
		registration.setUserCredentials(credentials);
		return registration;
	}
}