package com.nt.user.service;

import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nt.common.exception.AccountNotActiveException;
import com.nt.common.exception.InvalidCredentialsException;
import com.nt.common.utils.EmailUtility;
import com.nt.user.dto.PasswordChangeRequest;
import com.nt.user.dto.PasswordResetConfirmRequest;
import com.nt.user.dto.PasswordResetRequest;
import com.nt.user.dto.LoginRequest;
import com.nt.user.dto.LoginResponse;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.AccountNotificationType;
import com.nt.user.entity.UserRegistration;
import com.nt.user.entity.UserRole;
import com.nt.user.entity.UserStatus;
import com.nt.user.event.AccountNotificationEvent;
import com.nt.user.repository.UserCredentialsRepository;

@Service
public class AuthenticationService {

	private static final int MAX_PASSWORD_RESET_ATTEMPTS = 5;
	private static final SecureRandom SECURE_RANDOM = new SecureRandom();

	private final UserCredentialsRepository userCredentialsRepository;
	private final PasswordEncoder passwordEncoder;
	private final Set<String> configuredAdminUsernames;
	private final String configuredSuperAdminUsername;
	private final String configuredSuperAdminPasswordHash;
	@Autowired
	private ApplicationEventPublisher eventPublisher;
	private Duration passwordResetCodeTtl = Duration.ofMinutes(10);

	public AuthenticationService(
			UserCredentialsRepository userCredentialsRepository,
			PasswordEncoder passwordEncoder,
			@Value("${app.auth.admin-usernames:}") String adminUsernames,
			@Value("${app.auth.super-admin.username:}") String superAdminUsername,
			@Value("${app.auth.super-admin.password:}") String superAdminPassword) {
		this.userCredentialsRepository = userCredentialsRepository;
		this.passwordEncoder = passwordEncoder;
		this.configuredAdminUsernames = Arrays.stream((adminUsernames == null ? "" : adminUsernames).split(","))
				.map(String::trim)
				.filter(username -> !username.isEmpty())
				.map(username -> username.toLowerCase(Locale.ROOT))
				.collect(Collectors.toUnmodifiableSet());

		String normalizedSuperAdminUsername = superAdminUsername == null ? "" : superAdminUsername.trim();
		String configuredPassword = superAdminPassword == null ? "" : superAdminPassword;
		if (normalizedSuperAdminUsername.isBlank() != configuredPassword.isBlank()) {
			throw new IllegalStateException("APP_SUPER_ADMIN_USERNAME and APP_SUPER_ADMIN_PASSWORD must be configured together");
		}
		if (normalizedSuperAdminUsername.length() > 100 || configuredPassword.length() > 50) {
			throw new IllegalStateException("Configured super-admin credentials exceed the supported login field limits");
		}
		this.configuredSuperAdminUsername = normalizedSuperAdminUsername.isBlank() ? null : normalizedSuperAdminUsername;
		this.configuredSuperAdminPasswordHash = normalizedSuperAdminUsername.isBlank()
				? null
				: passwordEncoder.encode(configuredPassword);
	}

	@Value("${app.auth.password-reset.code-ttl:10m}")
	public void setPasswordResetCodeTtl(Duration passwordResetCodeTtl) {
		if (passwordResetCodeTtl == null || passwordResetCodeTtl.isZero() || passwordResetCodeTtl.isNegative()) {
			throw new IllegalArgumentException("Password reset code lifetime must be greater than zero");
		}
		this.passwordResetCodeTtl = passwordResetCodeTtl;
	}

	@Transactional(readOnly = true)
	public LoginResponse authenticate(LoginRequest request) {
		String requestedUsername = request.username().trim();
		if (configuredSuperAdminUsername != null && configuredSuperAdminUsername.equalsIgnoreCase(requestedUsername)) {
			if (!passwordEncoder.matches(request.password(), configuredSuperAdminPasswordHash)) {
				throw new InvalidCredentialsException();
			}
			return new LoginResponse(configuredSuperAdminUsername, "Super Administrator", "", UserRole.ADMIN);
		}

		UserCredentials credentials = userCredentialsRepository.findByUsernameIgnoreCase(requestedUsername)
				.orElseThrow(InvalidCredentialsException::new);

		if (!passwordEncoder.matches(request.password(), credentials.getPassword())) {
			throw new InvalidCredentialsException();
		}

		if (credentials.getUserStatus() == UserStatus.CREATED) {
			throw new AccountNotActiveException("Please verify your email before logging in");
		}
		if (credentials.getUserStatus() != UserStatus.ACTIVE) {
			throw new AccountNotActiveException("This account is inactive. Contact support");
		}

		UserRegistration user = credentials.getUserRegistration();
		UserRole role = configuredAdminUsernames.contains(credentials.getUsername().toLowerCase(Locale.ROOT))
				? UserRole.ADMIN
				: credentials.getRole() == null ? UserRole.USER : credentials.getRole();
		return new LoginResponse(credentials.getUsername(),
				user.getFirstName() + " " + user.getLastName(), user.getEmail(), role);
	}

	@Transactional
	public void changePassword(String username, PasswordChangeRequest request) {
		UserCredentials credentials = userCredentialsRepository.findByUsernameIgnoreCase(username)
				.orElseThrow(InvalidCredentialsException::new);
		if (!passwordEncoder.matches(request.currentPassword(), credentials.getPassword())) {
			throw new InvalidCredentialsException();
		}

		credentials.setPassword(passwordEncoder.encode(request.newPassword()));
		credentials.setUserUpdatedDate(new Date());
		userCredentialsRepository.save(credentials);
		publishNotification(credentials, AccountNotificationType.PASSWORD_CHANGED);
	}

	@Transactional
	public void requestPasswordReset(PasswordResetRequest request) {
		userCredentialsRepository.findByUserRegistration_EmailIgnoreCase(request.email().trim()).ifPresent(credentials -> {
			if (credentials.getUserRegistration() == null) {
				return;
			}
			String resetCode = generatePasswordResetCode();
			credentials.setPasswordResetCodeHash(passwordEncoder.encode(resetCode));
			credentials.setPasswordResetCodeExpiresAt(Date.from(Instant.now().plus(passwordResetCodeTtl)));
			credentials.setPasswordResetAttempts(0);
			credentials.setUserUpdatedDate(new Date());
			userCredentialsRepository.save(credentials);
			EmailUtility.sendPasswordResetEmail(credentials.getUserRegistration(), resetCode, passwordResetCodeTtl);
		});
	}

	@Transactional(noRollbackFor = IllegalArgumentException.class)
	public void confirmPasswordReset(PasswordResetConfirmRequest request) {
		UserCredentials credentials = userCredentialsRepository
				.findByUserRegistration_EmailIgnoreCase(request.email().trim())
				.orElseThrow(this::invalidPasswordResetCode);
		Date now = new Date();
		Date expiresAt = credentials.getPasswordResetCodeExpiresAt();
		String codeHash = credentials.getPasswordResetCodeHash();
		if (codeHash == null || expiresAt == null || !expiresAt.after(now)
				|| credentials.getPasswordResetAttempts() >= MAX_PASSWORD_RESET_ATTEMPTS) {
			if (codeHash != null && (expiresAt == null || !expiresAt.after(now))) {
				clearPasswordResetCode(credentials);
				userCredentialsRepository.save(credentials);
			}
			throw invalidPasswordResetCode();
		}

		if (request.code() == null || !passwordEncoder.matches(request.code(), codeHash)) {
			int attempts = credentials.getPasswordResetAttempts() + 1;
			credentials.setPasswordResetAttempts(attempts);
			if (attempts >= MAX_PASSWORD_RESET_ATTEMPTS) {
				credentials.setPasswordResetCodeHash(null);
				credentials.setPasswordResetCodeExpiresAt(null);
			}
			userCredentialsRepository.save(credentials);
			throw invalidPasswordResetCode();
		}

		credentials.setPassword(passwordEncoder.encode(request.newPassword()));
		credentials.setUserUpdatedDate(now);
		clearPasswordResetCode(credentials);
		userCredentialsRepository.save(credentials);
		publishNotification(credentials, AccountNotificationType.PASSWORD_RESET);
	}

	private void publishNotification(UserCredentials credentials, AccountNotificationType type) {
		UserRegistration recipient = credentials.getUserRegistration();
		if (recipient != null && recipient.getId() > 0) {
			eventPublisher.publishEvent(new AccountNotificationEvent(recipient.getId(), type));
		}
	}

	private String generatePasswordResetCode() {
		return String.format(Locale.ROOT, "%08d", SECURE_RANDOM.nextInt(100_000_000));
	}

	private IllegalArgumentException invalidPasswordResetCode() {
		return new IllegalArgumentException("Invalid or expired password reset code");
	}

	private void clearPasswordResetCode(UserCredentials credentials) {
		credentials.setPasswordResetCodeHash(null);
		credentials.setPasswordResetCodeExpiresAt(null);
		credentials.setPasswordResetAttempts(0);
	}
}