package com.nt.user.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import com.nt.user.service.UserRegistrationService;

@ExtendWith(MockitoExtension.class)
class EmailActivationControllerTest {

	@Mock
	private UserRegistrationService service;

	@InjectMocks
	private EmailActivationController controller;

	@Test
	void activatesAccountAndReturnsStandaloneSuccessPage() {
		when(service.updateUserStatus(42, "activation-token")).thenReturn("Activated");

		var response = controller.activateFromEmail("42", "activation-token");

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertTrue(response.getHeaders().getContentType().isCompatibleWith(MediaType.TEXT_HTML));
		assertTrue(response.getBody().contains("Email verified"));
		assertTrue(response.getBody().contains("You can log in whenever you are ready."));
		assertFalse(response.getBody().contains("localhost:5173"));
		assertFalse(response.getBody().contains("id=42"));
		verify(service).updateUserStatus(42, "activation-token");
	}

	@Test
	void returnsStandaloneInvalidLinkMessageWithoutLeakingServiceError() {
		when(service.updateUserStatus(42, "bad-token")).thenThrow(new IllegalArgumentException("secret token details"));

		var response = controller.activateFromEmail("42", "bad-token");

		assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
		assertTrue(response.getBody().contains("Verification unsuccessful"));
		assertFalse(response.getBody().contains("secret token details"));
	}

	@Test
	void rejectsMalformedLinkWithoutCallingActivationService() {
		var response = controller.activateFromEmail("not-a-number", "token");

		assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
		assertTrue(response.getBody().contains("Verification unsuccessful"));
		verifyNoInteractions(service);
	}
}