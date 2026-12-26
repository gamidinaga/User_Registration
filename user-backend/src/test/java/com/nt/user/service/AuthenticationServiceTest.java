package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.nt.common.exception.AccountNotActiveException;
import com.nt.common.exception.InvalidCredentialsException;
import com.nt.user.dto.LoginRequest;
import com.nt.user.dto.LoginResponse;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserRegistration;
import com.nt.user.entity.UserRole;
import com.nt.user.entity.UserStatus;
import com.nt.user.repository.UserCredentialsRepository;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

	@Mock
	private UserCredentialsRepository userCredentialsRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	private AuthenticationService authenticationService;

	private UserCredentials credentials;

	@BeforeEach
	void setUp() {
		UserRegistration user = new UserRegistration();
		user.setFirstName("Taylor");
		user.setLastName("Demo");
		user.setEmail("taylor.demo@example.com");

		credentials = new UserCredentials();
		credentials.setUsername("TaylorDemo");
		credentials.setPassword("stored-hash");
		credentials.setUserStatus(UserStatus.ACTIVE);
		credentials.setRole(UserRole.USER);
		credentials.setUserRegistration(user);
		authenticationService = new AuthenticationService(userCredentialsRepository, passwordEncoder, "", "", "");
	}

	@Test
	void returnsUserSummaryForValidActiveCredentials() {
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo")).thenReturn(Optional.of(credentials));
		when(passwordEncoder.matches("test-password", "stored-hash")).thenReturn(true);

		LoginResponse response = authenticationService.authenticate(new LoginRequest("TaylorDemo", "test-password"));

		assertEquals("TaylorDemo", response.username());
		assertEquals("Taylor Demo", response.fullName());
		assertEquals("taylor.demo@example.com", response.email());
		assertEquals(UserRole.USER, response.role());
	}

	@Test
	void configuredAdminUsernameReceivesAdminRoleCaseInsensitively() {
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo")).thenReturn(Optional.of(credentials));
		when(passwordEncoder.matches("test-password", "stored-hash")).thenReturn(true);
		AuthenticationService adminAuthenticationService =
				new AuthenticationService(userCredentialsRepository, passwordEncoder, "tAYLORdemo, anotherAdmin", "", "");

		LoginResponse response = adminAuthenticationService.authenticate(new LoginRequest("TaylorDemo", "test-password"));

		assertEquals(UserRole.ADMIN, response.role());
	}

	@Test
	void configuredSuperAdminCanLoginWithoutRegistration() {
		when(passwordEncoder.encode("root-secret")).thenReturn("encoded-root-secret");
		when(passwordEncoder.matches("root-secret", "encoded-root-secret")).thenReturn(true);
		AuthenticationService superAdminAuthenticationService = new AuthenticationService(
				userCredentialsRepository, passwordEncoder, "", "RootAdmin", "root-secret");

		LoginResponse response = superAdminAuthenticationService.authenticate(
				new LoginRequest("rootadmin", "root-secret"));

		assertEquals("RootAdmin", response.username());
		assertEquals("Super Administrator", response.fullName());
		assertEquals(UserRole.ADMIN, response.role());
		verifyNoInteractions(userCredentialsRepository);
	}

	@Test
	void rejectsIncorrectConfiguredSuperAdminPasswordWithoutDatabaseFallback() {
		when(passwordEncoder.encode("root-secret")).thenReturn("encoded-root-secret");
		when(passwordEncoder.matches("wrong-secret", "encoded-root-secret")).thenReturn(false);
		AuthenticationService superAdminAuthenticationService = new AuthenticationService(
				userCredentialsRepository, passwordEncoder, "", "RootAdmin", "root-secret");

		assertThrows(InvalidCredentialsException.class,
				() -> superAdminAuthenticationService.authenticate(new LoginRequest("RootAdmin", "wrong-secret")));

		verifyNoInteractions(userCredentialsRepository);
	}

	@Test
	void requiresSuperAdminUsernameAndPasswordToBeConfiguredTogether() {
		assertThrows(IllegalStateException.class,
				() -> new AuthenticationService(userCredentialsRepository, passwordEncoder, "", "RootAdmin", ""));
	}

	@Test
	void rejectsUnknownUsernameWithGenericCredentialMessage() {
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo")).thenReturn(Optional.empty());

		InvalidCredentialsException exception = assertThrows(InvalidCredentialsException.class,
				() -> authenticationService.authenticate(new LoginRequest("TaylorDemo", "test-password")));

		assertEquals("Invalid username or password", exception.getMessage());
	}

	@Test
	void rejectsIncorrectPasswordWithGenericCredentialMessage() {
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo")).thenReturn(Optional.of(credentials));
		when(passwordEncoder.matches("wrong-password", "stored-hash")).thenReturn(false);

		InvalidCredentialsException exception = assertThrows(InvalidCredentialsException.class,
				() -> authenticationService.authenticate(new LoginRequest("TaylorDemo", "wrong-password")));

		assertEquals("Invalid username or password", exception.getMessage());
	}

	@Test
	void requiresEmailActivationBeforeLogin() {
		credentials.setUserStatus(UserStatus.CREATED);
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo")).thenReturn(Optional.of(credentials));
		when(passwordEncoder.matches("test-password", "stored-hash")).thenReturn(true);

		AccountNotActiveException exception = assertThrows(AccountNotActiveException.class,
				() -> authenticationService.authenticate(new LoginRequest("TaylorDemo", "test-password")));

		assertEquals("Please verify your email before logging in", exception.getMessage());
	}

	@Test
	void rejectsInactiveAccountsAfterCheckingCredentials() {
		credentials.setUserStatus(UserStatus.INACTIVE);
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo")).thenReturn(Optional.of(credentials));
		when(passwordEncoder.matches("test-password", "stored-hash")).thenReturn(true);

		AccountNotActiveException exception = assertThrows(AccountNotActiveException.class,
				() -> authenticationService.authenticate(new LoginRequest("TaylorDemo", "test-password")));

		assertEquals("This account is inactive. Contact support", exception.getMessage());
	}

	@Test
	void loginRequestDiagnosticStringRedactsPassword() {
		assertFalse(new LoginRequest("TaylorDemo", "test-password").toString().contains("test-password"));
	}
}