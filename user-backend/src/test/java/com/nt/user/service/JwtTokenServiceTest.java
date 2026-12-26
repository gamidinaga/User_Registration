package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nt.user.dto.LoginResponse;
import com.nt.user.entity.UserRole;

class JwtTokenServiceTest {

	private JwtTokenService jwtTokenService;
	private LoginResponse adminUser;

	@BeforeEach
	void setUp() {
		jwtTokenService = new JwtTokenService(new ObjectMapper(),
				"0123456789abcdef0123456789abcdef", Duration.ofMinutes(20));
		adminUser = new LoginResponse("AdminDemo", "Admin Demo", "admin@example.com", UserRole.ADMIN);
	}

	@Test
	void issuesUniqueSignedTokensWithRoleAndSessionClaims() {
		String firstToken = jwtTokenService.issueAccessToken(adminUser, "session-1");
		String secondToken = jwtTokenService.issueAccessToken(adminUser, "session-1");

		JwtTokenService.AuthenticatedIdentity identity =
				jwtTokenService.validateAuthorizationHeader("Bearer " + firstToken);

		assertNotEquals(firstToken, secondToken);
		assertEquals("AdminDemo", identity.username());
		assertEquals(UserRole.ADMIN, identity.role());
		assertEquals("session-1", identity.sessionId());
	}

	@Test
	void rejectsTamperedToken() {
		String token = jwtTokenService.issueAccessToken(adminUser, "session-1");
		int lastIndex = token.length() - 1;
		String changedToken = token.substring(0, lastIndex) + (token.charAt(lastIndex) == 'a' ? 'b' : 'a');

		assertThrows(JwtTokenService.InvalidAccessTokenException.class,
				() -> jwtTokenService.validateAuthorizationHeader("Bearer " + changedToken));
	}

	@Test
	void rejectsExpiredToken() {
		String token = jwtTokenService.issueAccessToken(adminUser, "session-1", Instant.now().minus(Duration.ofMinutes(30)));

		assertThrows(JwtTokenService.InvalidAccessTokenException.class,
				() -> jwtTokenService.validateAuthorizationHeader("Bearer " + token));
	}

	@Test
	void rejectsShortConfiguredSigningSecret() {
		assertThrows(IllegalArgumentException.class,
				() -> new JwtTokenService(new ObjectMapper(), "too-short", Duration.ofMinutes(20)));
	}
}