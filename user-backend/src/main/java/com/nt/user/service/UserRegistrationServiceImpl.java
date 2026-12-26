package com.nt.user.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.nexalog.api.Logger;
import com.nexalog.api.LoggerFactory;
import com.nt.common.exception.RegistrationValidationException;
import com.nt.common.exception.UserNotFoundException;
import com.nt.common.exception.InvalidCredentialsException;
import com.nt.common.utils.Country;
import com.nt.common.utils.EmailUtility;
import com.nt.common.utils.State;
import com.nt.user.dto.UserRegistrationDto;
import com.nt.user.dto.UserProfileUpdateRequest;
import com.nt.user.dto.UserRoleAssignmentResponse;
import com.nt.user.entity.AccountNotificationType;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserLanguages;
import com.nt.user.entity.UserRegistration;
import com.nt.user.entity.UserRole;
import com.nt.user.entity.UserStatus;
import com.nt.user.event.AccountNotificationEvent;
import com.nt.user.repository.CountryRepository;
import com.nt.user.repository.StateRepository;
import com.nt.user.repository.UserCredentialsRepository;
import com.nt.user.repository.UserRegistrationRepository;

@Service(value = "regService")
@Transactional(propagation = Propagation.REQUIRED)
public class UserRegistrationServiceImpl implements UserRegistrationService {

	private static final Logger logger = LoggerFactory.getLogger(UserRegistrationServiceImpl.class);
	private static final int MAX_USERNAME_LENGTH = 100;
	private static final int MAX_VERIFICATION_ATTEMPTS = 5;
	private static final SecureRandom SECURE_RANDOM = new SecureRandom();
	private static final Map<Integer, String> languageMap = new HashMap<>();

	@Value("${app.registration.verification-code-ttl:10m}")
	private Duration verificationCodeTtl = Duration.ofMinutes(10);

	@Value("${app.auth.admin-usernames:}")
	private String configuredAdminUsernames = "";

	@Value("${app.auth.super-admin.username:}")
	private String configuredSuperAdminUsername = "";

	static {
		languageMap.put(11, "Telugu");
		languageMap.put(12, "English");
		languageMap.put(13, "Hindi");
	}

	@Autowired
	private UserRegistrationRepository userRegistrationRepository;

	@Autowired
	private CountryRepository countryRepository;

	@Autowired
	private StateRepository stateRepository;

	@Autowired
	private UserCredentialsRepository userCredentialsRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private ApplicationEventPublisher eventPublisher;

	@Autowired
	private AdminAuditLogService auditLogService;

	@Autowired
	private SupportRequestService supportRequestService;

	@Autowired
	private UserPreferencesService userPreferencesService;

	@Override
	@Transactional(readOnly = true)
	public List<Country> findAllCountryList() {
		logger.debug("Retrieving all countries from repository");
		return countryRepository.findAll();
	}

	@Override
	@Transactional(readOnly = true)
	public List<State> findAllStateList() {
		logger.debug("Retrieving all states from repository");
		return stateRepository.findAll();
	}

	@Override
	public UserRegistration createUser(UserRegistrationDto dto) {
		logger.info("Creating new user record for email: {}", dto.getEmail());
		ValidatedReferences references = validateReferences(dto);
		String requestedUsername = dto.getUsername() == null || dto.getUsername().isBlank()
				? dto.getFirstName() + dto.getLastName()
				: dto.getUsername().trim();
		UserRegistration userRegistration = new UserRegistration();
		userRegistration.setFirstName(dto.getFirstName());
		userRegistration.setLastName(dto.getLastName());
		userRegistration.setDob(toDatabaseDate(dto.getDob()));
		userRegistration.setEmail(dto.getEmail());
		userRegistration.setPhone(dto.getPhone());
		userRegistration.setAddress(dto.getAddress());
		userRegistration.setCountry(references.country());
		userRegistration.setState(references.state());
		userRegistration.setGender(dto.getGender());

		List<UserLanguages> userLanguagesList = new ArrayList<>();
		for (Integer parsedId : references.languageIds()) {
			UserLanguages userLanguages = new UserLanguages();
			userLanguages.setLangId(parsedId);
			userLanguages.setLangDesc(languageMap.get(parsedId));
			userLanguages.setUserReg(userRegistration);
			userLanguagesList.add(userLanguages);
		}
		userRegistration.setUserlanguagesSet(userLanguagesList);

		String verificationCode = generateVerificationCode();
		UserCredentials userCredentials = new UserCredentials();
		userCredentials.setUsername(createUniqueUsername(requestedUsername));
		userCredentials.setUserStatus(UserStatus.CREATED);
		userCredentials.setRole(UserRole.USER);
		userCredentials.setAuthValue(passwordEncoder.encode(verificationCode));
		userCredentials.setVerificationCodeExpiresAt(Date.from(Instant.now().plus(verificationCodeTtl)));
		userCredentials.setVerificationAttempts(0);
		userCredentials.setPassword(passwordEncoder.encode(dto.getPassword()));
		userCredentials.setUserCreatedDate(new Date());
		userCredentials.setUserRegistration(userRegistration);
		userRegistration.setUserCredentials(userCredentials);

		UserRegistration saved = userRegistrationRepository.save(userRegistration);
		logger.info("Persisted new user with ID: {}; triggering verification email", saved.getId());
		EmailUtility.sendEmailToUser(saved, verificationCode, verificationCodeTtl);
		return saved;
	}

	@Override
	public UserRegistration updateUser(UserRegistrationDto dto) {
		return updateUser(dto, "SYSTEM");
	}

	@Override
	public UserRegistration updateUser(UserRegistrationDto dto, String actorUsername) {
		logger.info("Start of updateUser for ID: {}", dto.getUserid());
		ValidatedReferences references = validateReferences(dto);
		UserRegistration managedUser = userRegistrationRepository.findById(dto.getUserid())
				.orElseThrow(() -> {
					logger.warn("Update failed: user not found with ID: {}", dto.getUserid());
					return new UserNotFoundException(dto.getUserid());
				});
		Integer auditActorId = auditLogService.findActorUserId(actorUsername);
		List<String> changedFields = changedProfileFields(managedUser, dto, references);

		managedUser.setFirstName(dto.getFirstName());
		managedUser.setLastName(dto.getLastName());
		managedUser.setDob(toDatabaseDate(dto.getDob()));
		managedUser.setEmail(dto.getEmail());
		managedUser.setPhone(dto.getPhone());
		managedUser.setAddress(dto.getAddress());
		managedUser.setCountry(references.country());
		managedUser.setState(references.state());
		managedUser.setGender(dto.getGender());

		UserCredentials credentialToUpdate = managedUser.getUserCredentials();
		if (credentialToUpdate != null) {
			credentialToUpdate.setUsername(dto.getUsername());
			if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
				credentialToUpdate.setPassword(passwordEncoder.encode(dto.getPassword()));
			}
			credentialToUpdate.setUserUpdatedDate(new Date());
		}

		managedUser.getUserlanguagesSet().clear();
		for (Integer parsedId : references.languageIds()) {
			UserLanguages lang = new UserLanguages();
			lang.setLangId(parsedId);
			lang.setLangDesc(languageMap.get(parsedId));
			lang.setUserReg(managedUser);
			managedUser.getUserlanguagesSet().add(lang);
		}

		UserRegistration updated = userRegistrationRepository.save(managedUser);
		if (!changedFields.isEmpty()) {
			auditLogService.recordUserAction(
					actorUsername, auditActorId, updated, "USER_UPDATED", changedFieldsSummary(changedFields));
		}
		publishNotification(updated, AccountNotificationType.PROFILE_UPDATED);
		if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
			publishNotification(updated, AccountNotificationType.PASSWORD_CHANGED);
		}
		logger.info("End of updateUser for ID: {}", dto.getUserid());
		return updated;
	}

	@Override
	@Transactional(readOnly = true)
	public UserRegistrationDto getCurrentUserProfile(String username) {
		UserCredentials credentials = userCredentialsRepository.findByUsernameIgnoreCase(username)
				.orElseThrow(InvalidCredentialsException::new);
		if (credentials.getUserRegistration() == null) {
			throw new InvalidCredentialsException();
		}
		return loadUserById(credentials.getUserRegistration().getId());
	}

	@Override
	public UserRegistrationDto updateCurrentUserProfile(String username, UserProfileUpdateRequest request) {
		UserCredentials credentials = userCredentialsRepository.findByUsernameIgnoreCase(username)
				.orElseThrow(InvalidCredentialsException::new);
		UserRegistration registration = credentials.getUserRegistration();
		if (registration == null) {
			throw new InvalidCredentialsException();
		}

		String updatedUsername = request.username().trim();
		String updatedEmail = request.email().trim();
		Map<String, String> errors = new LinkedHashMap<>();
		if (userCredentialsRepository.existsByUsernameIgnoreCaseAndIdNot(updatedUsername, credentials.getId())) {
			errors.put("username", "This username is already in use");
		}
		if (userRegistrationRepository.existsByEmailIgnoreCaseAndIdNot(updatedEmail, registration.getId())) {
			errors.put("email", "This email address is already in use");
		}
		if (!errors.isEmpty()) {
			throw new RegistrationValidationException(errors);
		}
		Integer auditActorId = auditLogService.findActorUserId(username);
		String updatedPhone = request.phone() == null ? null : request.phone().trim();
		List<String> changedFields = new ArrayList<>();
		addChangedField(changedFields, "username", !java.util.Objects.equals(credentials.getUsername(), updatedUsername));
		addChangedField(changedFields, "email", !java.util.Objects.equals(registration.getEmail(), updatedEmail));
		addChangedField(changedFields, "phone", !java.util.Objects.equals(registration.getPhone(), updatedPhone));

		credentials.setUsername(updatedUsername);
		credentials.setUserUpdatedDate(new Date());
		registration.setEmail(updatedEmail);
		registration.setPhone(updatedPhone);
		userCredentialsRepository.save(credentials);
		userRegistrationRepository.save(registration);
		if (!changedFields.isEmpty()) {
			auditLogService.recordUserAction(
					username, auditActorId, registration, "PROFILE_UPDATED", changedFieldsSummary(changedFields));
		}
		publishNotification(registration, AccountNotificationType.PROFILE_UPDATED);
		return loadUserById(registration.getId());
	}

	@Override
	@Transactional(readOnly = true)
	public List<UserRegistrationDto> getAllUsers() {
		logger.debug("Fetching all user entities");
		List<UserRegistrationDto> usersListDto = new ArrayList<>();
		userRegistrationRepository.findAll().forEach(userEntity -> {
			UserRegistrationDto userDto = new UserRegistrationDto();
			userDto.setUserid(userEntity.getId());
			userDto.setFirstName(userEntity.getFirstName());
			userDto.setLastName(userEntity.getLastName());
			userDto.setDob(toDtoDate(userEntity.getDob()));
			userDto.setEmail(userEntity.getEmail());
			userDto.setPhone(userEntity.getPhone());
			userDto.setAddress(userEntity.getAddress());
			if (userEntity.getCountry() != null) {
				userDto.setCountryCode(userEntity.getCountry().getCountryCode());
			}
			if (userEntity.getState() != null) {
				userDto.setStateCode(userEntity.getState().getStateCode());
			}
			userDto.setGender(userEntity.getGender());

			StringBuilder sb = new StringBuilder();
			userEntity.getUserlanguagesSet().forEach(userLang -> {
				if (sb.length() > 0) {
					sb.append(", ");
				}
				sb.append(userLang.getLangDesc());
			});
			userDto.setLangDesc(sb.toString());

			if (userEntity.getUserCredentials() != null) {
				userDto.setUserCredId(userEntity.getUserCredentials().getId());
				userDto.setUsername(userEntity.getUserCredentials().getUsername());
				userDto.setRole(effectiveRole(userEntity.getUserCredentials()));
				userDto.setUserStatus(userEntity.getUserCredentials().getUserStatus().name());
			}
			usersListDto.add(userDto);
		});
		return usersListDto;
	}

	@Override
	public UserRoleAssignmentResponse assignUserRole(int userId, UserRole role) {
		return assignUserRole(userId, role, "SYSTEM");
	}

	@Override
	public UserRoleAssignmentResponse assignUserRole(int userId, UserRole role, String actorUsername) {
		if (role != UserRole.ADMIN) {
			throw new IllegalArgumentException("Only the ADMIN role can be assigned from the user directory");
		}

		UserRegistration user = userRegistrationRepository.findById(userId)
				.orElseThrow(() -> new UserNotFoundException(userId));
		UserCredentials credentials = user.getUserCredentials();
		if (credentials == null) {
			throw new IllegalArgumentException("This account does not have login credentials");
		}

		boolean roleChanged = credentials.getRole() != UserRole.ADMIN;
		credentials.setRole(UserRole.ADMIN);
		userCredentialsRepository.save(credentials);
		if (roleChanged) {
			publishNotification(user, AccountNotificationType.ADMIN_ROLE_ASSIGNED);
			auditLogService.recordUserAction(actorUsername, user, "ROLE_ASSIGNED", "Assigned ADMIN role.");
		}
		return new UserRoleAssignmentResponse(user.getId(), credentials.getUsername(), UserRole.ADMIN);
	}

	@Override
	public String adminActivateUser(int userId) {
		return adminActivateUser(userId, "SYSTEM");
	}

	@Override
	public String adminActivateUser(int userId, String actorUsername) {
		UserRegistration user = userRegistrationRepository.findById(userId)
				.orElseThrow(() -> new UserNotFoundException(userId));
		UserCredentials credentials = user.getUserCredentials();
		if (credentials == null) {
			throw new IllegalArgumentException("This account does not have login credentials");
		}
		if (credentials.getUserStatus() != UserStatus.CREATED) {
			throw new IllegalArgumentException("Only accounts awaiting email verification can be admin-activated");
		}

		credentials.setUserStatus(UserStatus.ACTIVE);
		credentials.setUserActivationDate(new Date());
		credentials.setUserUpdatedDate(new Date());
		credentials.setAuthValue("");
		credentials.setVerificationCodeExpiresAt(null);
		credentials.setVerificationAttempts(0);
		userRegistrationRepository.save(user);
		publishNotification(user, AccountNotificationType.ACCOUNT_ACTIVATED);
		auditLogService.recordUserAction(actorUsername, user, "ACCOUNT_ACTIVATED", "Account activated by an administrator.");
		return "User account (ID: " + userId + ") has been activated by an administrator.";
	}

	@Override
	public String deleteUserById(int userId) {
		return deleteUserById(userId, "SYSTEM");
	}

	@Override
	public String deleteUserById(int userId, String actorUsername) {
		logger.info("Deleting user with ID: {}", userId);
		UserRegistration user = userRegistrationRepository.findById(userId).orElse(null);
		if (user == null) {
			logger.warn("Delete failed: user not found with ID: {}", userId);
			throw new UserNotFoundException(userId);
		}
		auditLogService.recordUserAction(actorUsername, user, "USER_DELETED", "Account removed by an administrator.");
		supportRequestService.deleteRequestsForAccount(userId);
		userPreferencesService.deleteForAccount(userId);
		userRegistrationRepository.deleteById(userId);
		logger.info("Deleted user with ID: {}", userId);
		return "User with ID " + userId + " deleted successfully";
	}

	@Override
	@Transactional(readOnly = true)
	public UserRegistrationDto loadUserById(int userId) {
		logger.debug("Loading user by ID: {}", userId);
		UserRegistration userEntity = userRegistrationRepository.findById(userId).orElse(null);
		if (userEntity == null) {
			logger.warn("No user found for ID: {}", userId);
			return null;
		}
		UserRegistrationDto dto = new UserRegistrationDto();
		dto.setUserid(userEntity.getId());
		dto.setFirstName(userEntity.getFirstName());
		dto.setLastName(userEntity.getLastName());
		dto.setDob(toDtoDate(userEntity.getDob()));
		dto.setEmail(userEntity.getEmail());
		dto.setPhone(userEntity.getPhone());
		dto.setAddress(userEntity.getAddress());
		if (userEntity.getCountry() != null) {
			dto.setCountryCode(userEntity.getCountry().getCountryCode());
		}
		if (userEntity.getState() != null) {
			dto.setStateCode(userEntity.getState().getStateCode());
		}
		List<String> userLangId = new ArrayList<>();
		StringBuilder sb = new StringBuilder();
		userEntity.getUserlanguagesSet().forEach(userLang -> {
			userLangId.add(String.valueOf(userLang.getLangId()));
			if (sb.length() > 0) {
				sb.append(", ");
			}
			sb.append(userLang.getLangDesc());
		});
		dto.setLangId(userLangId.toArray(new String[0]));
		dto.setLangDesc(sb.toString());
		dto.setGender(userEntity.getGender());
		if (userEntity.getUserCredentials() != null) {
			dto.setUserCredId(userEntity.getUserCredentials().getId());
			dto.setUsername(userEntity.getUserCredentials().getUsername());
			dto.setRole(effectiveRole(userEntity.getUserCredentials()));
			dto.setUserStatus(userEntity.getUserCredentials().getUserStatus().name());
		}
		return dto;
	}

	private UserRole effectiveRole(UserCredentials credentials) {
		boolean configuredAdmin = Arrays.stream(configuredAdminUsernames.split(","))
				.map(String::trim)
				.anyMatch(username -> username.equalsIgnoreCase(credentials.getUsername()));
		return configuredAdmin || credentials.getRole() == UserRole.ADMIN ? UserRole.ADMIN : UserRole.USER;
	}

	private String createUniqueUsername(String baseUsername) {
		String normalizedBase = baseUsername.isBlank() ? "user" : baseUsername;
		String candidate = normalizedBase.substring(0, Math.min(normalizedBase.length(), MAX_USERNAME_LENGTH));
		int suffix = 2;
		while (userCredentialsRepository.existsByUsernameIgnoreCase(candidate)
				|| (!configuredSuperAdminUsername.isBlank()
						&& candidate.equalsIgnoreCase(configuredSuperAdminUsername))) {
			String suffixText = Integer.toString(suffix++);
			int baseLength = MAX_USERNAME_LENGTH - suffixText.length();
			candidate = normalizedBase.substring(0, Math.min(normalizedBase.length(), baseLength)) + suffixText;
		}
		return candidate;
	}

	private String generateVerificationCode() {
		return String.format(Locale.ROOT, "%08d", SECURE_RANDOM.nextInt(100_000_000));
	}

	private ValidatedReferences validateReferences(UserRegistrationDto dto) {
		Map<String, String> errors = new LinkedHashMap<>();
		Country country = dto.getCountryCode() == null ? null
				: countryRepository.findByCountryCode(dto.getCountryCode()).orElse(null);
		State state = dto.getStateCode() == null ? null
				: stateRepository.findByStateCode(dto.getStateCode()).orElse(null);
		if (country == null) {
			errors.put("countryCode", "Please select a valid country");
		}
		if (state == null) {
			errors.put("stateCode", "Please select a valid state");
		}

		List<Integer> languageIds = new ArrayList<>();
		if (dto.getLangId() == null || dto.getLangId().length == 0) {
			errors.put("langId", "Select at least one valid language");
		} else {
			for (String languageId : dto.getLangId()) {
				try {
					int parsedId = Integer.parseInt(languageId);
					if (languageMap.containsKey(parsedId)) {
						languageIds.add(parsedId);
					} else {
						errors.put("langId", "Select only supported languages");
					}
				} catch (NumberFormatException ex) {
					errors.put("langId", "Select only supported languages");
				}
			}
		}

		if (!errors.isEmpty()) {
			throw new RegistrationValidationException(errors);
		}
		return new ValidatedReferences(country, state, languageIds);
	}

	private static Date toDatabaseDate(LocalDate dob) {
		return Date.from(dob.atStartOfDay(ZoneOffset.UTC).toInstant());
	}

	private static LocalDate toDtoDate(Date dob) {
		return LocalDate.ofInstant(Instant.ofEpochMilli(dob.getTime()), ZoneOffset.UTC);
	}

	private record ValidatedReferences(Country country, State state, List<Integer> languageIds) {
	}

	private List<String> changedProfileFields(UserRegistration user, UserRegistrationDto dto, ValidatedReferences references) {
		List<String> changedFields = new ArrayList<>();
		addChangedField(changedFields, "first name", !java.util.Objects.equals(user.getFirstName(), dto.getFirstName()));
		addChangedField(changedFields, "last name", !java.util.Objects.equals(user.getLastName(), dto.getLastName()));
		addChangedField(changedFields, "date of birth", !java.util.Objects.equals(user.getDob(), toDatabaseDate(dto.getDob())));
		addChangedField(changedFields, "email", !java.util.Objects.equals(user.getEmail(), dto.getEmail()));
		addChangedField(changedFields, "phone", !java.util.Objects.equals(user.getPhone(), dto.getPhone()));
		addChangedField(changedFields, "address", !java.util.Objects.equals(user.getAddress(), dto.getAddress()));
		addChangedField(changedFields, "country", !java.util.Objects.equals(
				user.getCountry() == null ? null : user.getCountry().getCountryCode(),
				references.country() == null ? null : references.country().getCountryCode()));
		addChangedField(changedFields, "state", !java.util.Objects.equals(
				user.getState() == null ? null : user.getState().getStateCode(),
				references.state() == null ? null : references.state().getStateCode()));
		addChangedField(changedFields, "gender", !java.util.Objects.equals(user.getGender(), dto.getGender()));
		List<Integer> existingLanguages = user.getUserlanguagesSet().stream()
				.map(UserLanguages::getLangId)
				.sorted()
				.toList();
		List<Integer> updatedLanguages = references.languageIds().stream().sorted().toList();
		addChangedField(changedFields, "languages", !existingLanguages.equals(updatedLanguages));
		UserCredentials credentials = user.getUserCredentials();
		if (credentials != null) {
			addChangedField(changedFields, "username", !java.util.Objects.equals(credentials.getUsername(), dto.getUsername()));
		}
		addChangedField(changedFields, "password", dto.getPassword() != null && !dto.getPassword().isBlank());
		return changedFields;
	}

	private void addChangedField(List<String> changedFields, String field, boolean changed) {
		if (changed) {
			changedFields.add(field);
		}
	}

	private String changedFieldsSummary(List<String> changedFields) {
		return "Changed fields: " + String.join(", ", changedFields) + ".";
	}

	@Override
	public String updateUserStatus(int userId, String token) {
		logger.info("Verifying activation token for user ID: {}", userId);
		UserRegistration userToUpdate = userRegistrationRepository.findById(userId)
				.orElseThrow(() -> {
					logger.warn("Activation failed: user not found with ID: {}", userId);
					return new UserNotFoundException(userId);
				});

		UserCredentials credentialToUpdate = userToUpdate.getUserCredentials();
		if (credentialToUpdate == null) {
			logger.error("Credentials record missing for user ID: {}", userId);
			throw new IllegalStateException("Credentials record missing for user ID: " + userId);
		}
		if (credentialToUpdate.getUserStatus() == UserStatus.ACTIVE) {
			logger.info("User account (ID: {}) is already verified and active", userId);
			return "User account (ID: " + userId + ") is already verified and active.";
		}
		if (token == null || token.isBlank() || !token.equals(credentialToUpdate.getAuthValue())) {
			logger.warn("Invalid or missing verification token for user ID: {}", userId);
			throw new IllegalArgumentException("Invalid or missing verification token.");
		}

		credentialToUpdate.setUserStatus(UserStatus.ACTIVE);
		credentialToUpdate.setUserActivationDate(new Date());
		credentialToUpdate.setAuthValue("");
		userRegistrationRepository.save(userToUpdate);
		publishNotification(userToUpdate, AccountNotificationType.EMAIL_VERIFIED);
		logger.info("User account (ID: {}) verified and activated successfully", userId);

		return "Email verified! User account (ID: " + userId + ") has been activated successfully.";
	}

	@Override
	@Transactional(noRollbackFor = IllegalArgumentException.class)
	public String verifyEmail(String email, String code) {
		String invalidCodeMessage = "Invalid or expired verification code.";
		UserRegistration registration = userRegistrationRepository.findByEmailIgnoreCase(email == null ? "" : email.trim())
				.orElseThrow(() -> {
					logger.warn("Email verification rejected: registration not found");
					return new IllegalArgumentException(invalidCodeMessage);
				});
		UserCredentials credentials = registration.getUserCredentials();
		if (credentials == null) {
			logger.warn("Email verification rejected: credentials record missing");
			throw new IllegalArgumentException(invalidCodeMessage);
		}
		if (credentials.getUserStatus() == UserStatus.ACTIVE) {
			return "Email is already verified.";
		}

		Date now = new Date();
		Date expiresAt = credentials.getVerificationCodeExpiresAt();
		if (expiresAt == null || !expiresAt.after(now)) {
			logger.warn("Email verification rejected: verification code expired or expiry missing");
			throw new IllegalArgumentException(invalidCodeMessage);
		}
		if (credentials.getVerificationAttempts() >= MAX_VERIFICATION_ATTEMPTS) {
			logger.warn("Email verification rejected: maximum incorrect attempts reached");
			throw new IllegalArgumentException(invalidCodeMessage);
		}

		if (code == null || credentials.getAuthValue() == null
				|| !passwordEncoder.matches(code, credentials.getAuthValue())) {
			int attempts = credentials.getVerificationAttempts() + 1;
			credentials.setVerificationAttempts(attempts);
			if (attempts >= MAX_VERIFICATION_ATTEMPTS) {
				credentials.setVerificationCodeExpiresAt(now);
			}
			userRegistrationRepository.save(registration);
			logger.warn("Email verification rejected: code mismatch (attempt {} of {})", attempts,
					MAX_VERIFICATION_ATTEMPTS);
			throw new IllegalArgumentException(invalidCodeMessage);
		}

		credentials.setUserStatus(UserStatus.ACTIVE);
		credentials.setUserActivationDate(now);
		credentials.setAuthValue("");
		credentials.setVerificationCodeExpiresAt(null);
		credentials.setVerificationAttempts(0);
		userRegistrationRepository.save(registration);
		publishNotification(registration, AccountNotificationType.EMAIL_VERIFIED);
		logger.info("Email verified and account activated for username: {}", credentials.getUsername());
		return "Email verified. Your account is ready to log in.";
	}

	private void publishNotification(UserRegistration recipient, AccountNotificationType type) {
		if (recipient.getId() > 0) {
			eventPublisher.publishEvent(new AccountNotificationEvent(recipient.getId(), type));
		}
	}
}
