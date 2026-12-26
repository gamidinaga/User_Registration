package com.nt.user.controller;

import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.nt.common.exception.UserNotFoundException;
import com.nt.user.service.UserRegistrationService;

@RestController
public class EmailActivationController {

	private static final String SUCCESS_PAGE = "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>Email verified</title></head><body><main><h1>Email verified</h1><p>Your email address is verified. You can log in whenever you are ready.</p></main></body></html>";
	private static final String INVALID_LINK_PAGE = "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>Verification unsuccessful</title></head><body><main><h1>Verification unsuccessful</h1><p>This verification link is invalid or expired. Please use the latest link from your registration email.</p></main></body></html>";
	private static final String ERROR_PAGE = "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><title>Verification unavailable</title></head><body><main><h1>Verification unavailable</h1><p>We could not verify your email right now. Please try again later.</p></main></body></html>";

	@Autowired
	private UserRegistrationService service;

	@GetMapping(path = "/activate", produces = MediaType.TEXT_HTML_VALUE)
	public ResponseEntity<String> activateFromEmail(
			@RequestParam(value = "id", required = false) String userId,
			@RequestParam(value = "token", required = false) String token) {
		if (userId == null || !userId.matches("\\d+") || token == null || token.isBlank()) {
			return htmlResponse(HttpStatus.BAD_REQUEST, INVALID_LINK_PAGE);
		}

		try {
			service.updateUserStatus(Integer.parseInt(userId), token);
			return htmlResponse(HttpStatus.OK, SUCCESS_PAGE);
		} catch (IllegalArgumentException | UserNotFoundException ex) {
			return htmlResponse(HttpStatus.BAD_REQUEST, INVALID_LINK_PAGE);
		} catch (RuntimeException ex) {
			return htmlResponse(HttpStatus.INTERNAL_SERVER_ERROR, ERROR_PAGE);
		}
	}

	private ResponseEntity<String> htmlResponse(HttpStatus status, String page) {
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8));
		headers.setCacheControl(CacheControl.noStore());
		headers.set("X-Content-Type-Options", "nosniff");
		return new ResponseEntity<>(page, headers, status);
	}
}