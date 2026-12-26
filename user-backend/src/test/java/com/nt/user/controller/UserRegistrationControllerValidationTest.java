package com.nt.user.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.nt.common.exception.GlobalExceptionHandler;
import com.nt.common.exception.RegistrationValidationException;
import com.nt.user.dto.EmailVerificationRequest;
import com.nt.user.dto.UserRegistrationDto;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserRegistration;
import com.nt.user.entity.UserStatus;
import com.nt.user.service.UserRegistrationService;

@ExtendWith(MockitoExtension.class)
class UserRegistrationControllerValidationTest {

	@Mock
	private UserRegistrationService service;

	@InjectMocks
	private UserRegistrationRestController controller;

	@Test
	void returnsPasswordFieldErrorWhenPasswordIsBlank() {
		UserRegistrationDto dto = new UserRegistrationDto();
		dto.setEmail("person@example.com");
		dto.setPassword("   ");

		var response = controller.createUser(dto);

		assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
		assertEquals("Password is required", response.getBody().getErrors().get("password"));
		verifyNoInteractions(service);
	}

	@Test
	void includesCreatedUsernameInsteadOfDatabaseIdInSuccessMessage() {
		UserCredentials credentials = new UserCredentials();
		credentials.setUsername("MorganDemo");
		credentials.setUserStatus(UserStatus.CREATED);

		UserRegistration created = new UserRegistration();
		created.setId(3);
		created.setFirstName("Morgan");
		created.setLastName("Demo");
		created.setEmail("morgan.demo@example.com");
		created.setUserCredentials(credentials);
		when(service.createUser(org.mockito.ArgumentMatchers.any(UserRegistrationDto.class))).thenReturn(created);

		UserRegistrationDto dto = new UserRegistrationDto();
		dto.setPassword("test-password");
		var response = controller.createUser(dto);

		assertEquals(HttpStatus.CREATED, response.getStatusCode());
		assertEquals("User with username MorganDemo created successfully", response.getBody().getMessage());
		assertEquals("MorganDemo", response.getBody().getData().username());
	}

	@Test
	void wrapsReferenceErrorsInTheApiResponseFieldErrors() {
		RegistrationValidationException exception = new RegistrationValidationException(
				Map.of("countryCode", "Please select a valid country"));

		var response = new GlobalExceptionHandler().handleRegistrationValidation(exception);

		assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
		assertEquals("Please select a valid country", response.getBody().getErrors().get("countryCode"));
	}

	@Test
	void verifiesEmailUsingSubmittedCode() {
		when(service.verifyEmail("person@example.com", "00123456"))
				.thenReturn("Email verified. Your account is ready to log in.");

		var response = controller.verifyEmail(new EmailVerificationRequest("person@example.com", "00123456"));

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals("Email verified. Your account is ready to log in.", response.getBody().getMessage());
		org.mockito.Mockito.verify(service).verifyEmail("person@example.com", "00123456");
	}
}