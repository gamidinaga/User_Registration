package com.nt.user.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nt.common.exception.InvalidCredentialsException;
import com.nt.user.dto.AuthSessionResponse;
import com.nt.user.dto.LoginRequest;
import com.nt.user.dto.LoginResponse;
import com.nt.user.entity.UserRole;
import com.nt.user.service.AuthenticationService;
import com.nt.user.service.JwtTokenService;
import com.nt.user.service.SessionService;
import com.nt.user.service.UserSessionHistoryService;

import jakarta.servlet.http.HttpSession;

@ExtendWith(MockitoExtension.class)
class AuthenticationSessionTest {

	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private UserSessionHistoryService userSessionHistoryService;

	private SessionService sessionService;
	private JwtTokenService jwtTokenService;
	private AuthenticationRestController controller;

	@BeforeEach
	void setUp() {
		jwtTokenService = new JwtTokenService(new ObjectMapper(),
				"0123456789abcdef0123456789abcdef", Duration.ofMinutes(20));
		sessionService = new SessionService(Duration.ofMinutes(20), jwtTokenService, userSessionHistoryService);
		controller = new AuthenticationRestController(authenticationService, sessionService);
	}

	private void stubHistoryIds() {
		AtomicLong historyIds = new AtomicLong();
		when(userSessionHistoryService.startSession(anyString())).thenAnswer(invocation -> historyIds.incrementAndGet());
	}

	@Test
	void successfulLoginCreatesOpaqueSessionAndKeepsLoginResponseContract() {
		stubHistoryIds();
		LoginRequest loginRequest = new LoginRequest("TaylorDemo", "test-password");
		LoginResponse user = new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com");
		when(authenticationService.authenticate(loginRequest)).thenReturn(user);
		MockHttpServletRequest request = new MockHttpServletRequest();

		var response = controller.login(loginRequest, request);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		assertEquals(user.username(), response.getBody().getData().username());
		assertEquals(user.role(), response.getBody().getData().role());
		assertNotNull(response.getBody().getData().accessToken());
		HttpSession session = request.getSession(false);
		assertNotNull(session);
		assertEquals(1200, session.getMaxInactiveInterval());
		assertEquals(user, session.getAttribute(SessionService.AUTHENTICATED_USER));
		assertTrue(session.getAttribute(SessionService.CSRF_TOKEN).toString().length() >= 40);

		MockHttpServletRequest anotherRequest = new MockHttpServletRequest();
		sessionService.startSession(anotherRequest, user);
		assertNotEquals(session.getId(), anotherRequest.getSession(false).getId());
		assertNotEquals(session.getAttribute(SessionService.CSRF_TOKEN),
				anotherRequest.getSession(false).getAttribute(SessionService.CSRF_TOKEN));
	}

	@Test
	void failedLoginDoesNotCreateSession() {
		LoginRequest loginRequest = new LoginRequest("TaylorDemo", "wrong-password");
		when(authenticationService.authenticate(loginRequest)).thenThrow(new InvalidCredentialsException());
		MockHttpServletRequest request = new MockHttpServletRequest();

		assertThrows(InvalidCredentialsException.class, () -> controller.login(loginRequest, request));

		assertNull(request.getSession(false));
	}

	@Test
	void sessionEndpointReturnsProfileAndSlidingExpiryMetadata() {
		stubHistoryIds();
		LoginResponse user = new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com");
		MockHttpServletRequest request = new MockHttpServletRequest();
		sessionService.startSession(request, user);

		var response = controller.session(request);

		AuthSessionResponse data = response.getBody().getData();
		assertEquals(user, data.user());
		assertEquals(1200, data.idleTimeoutSeconds());
		assertTrue(data.expiresAt() > System.currentTimeMillis());
		assertNotNull(data.csrfToken());
		assertNotNull(data.accessToken());
	}

	@Test
	void logoutInvalidatesCurrentSession() {
		stubHistoryIds();
		MockHttpServletRequest request = new MockHttpServletRequest();
		sessionService.startSession(request, new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"));

		controller.logout(request);

		assertNull(request.getSession(false));
		verify(userSessionHistoryService).endSession(1L, com.nt.user.entity.UserSessionHistoryStatus.SIGNED_OUT);
	}

	@Test
	void userCanRevokeAnotherOwnedSessionButNotTheCurrentSession() {
		stubHistoryIds();
		MockHttpServletRequest currentRequest = new MockHttpServletRequest();
		sessionService.startSession(currentRequest, new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"));
		MockHttpServletRequest otherRequest = new MockHttpServletRequest();
		sessionService.startSession(otherRequest, new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"));
		when(userSessionHistoryService.isOwnedBy("TaylorDemo", 2L)).thenReturn(true);

		assertTrue(sessionService.revokeSession("TaylorDemo", 2L, currentRequest.getSession(false)));
		assertNull(otherRequest.getSession(false));
		assertThrows(IllegalArgumentException.class,
				() -> sessionService.revokeSession("TaylorDemo", 1L, currentRequest.getSession(false)));
		verify(userSessionHistoryService).endSession(2L, com.nt.user.entity.UserSessionHistoryStatus.REVOKED);
	}

	@Test
	void userCannotRevokeASessionOwnedByAnotherAccount() {
		stubHistoryIds();
		MockHttpServletRequest currentRequest = new MockHttpServletRequest();
		sessionService.startSession(currentRequest, new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"));
		when(userSessionHistoryService.isOwnedBy("TaylorDemo", 99L)).thenReturn(false);

		assertFalse(sessionService.revokeSession("TaylorDemo", 99L, currentRequest.getSession(false)));
	}

	@Test
	void protectedMutationRequiresSessionAndCsrfToken() throws Exception {
		stubHistoryIds();
		SessionAuthenticationInterceptor interceptor = new SessionAuthenticationInterceptor(
				sessionService, jwtTokenService, new ObjectMapper().findAndRegisterModules());
		HandlerMethod handler = new HandlerMethod(new ProtectedHandler(), ProtectedHandler.class.getMethod("mutate"));
		MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/users/4");
		MockHttpServletResponse response = new MockHttpServletResponse();

		assertFalse(interceptor.preHandle(request, response, handler));
		assertEquals(HttpStatus.UNAUTHORIZED.value(), response.getStatus());

		sessionService.startSession(request, new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"));
		HttpSession session = request.getSession(false);
		request.addHeader(sessionService.csrfHeaderName(), session.getAttribute(SessionService.CSRF_TOKEN));
		assertTrue(interceptor.preHandle(request, response, handler));

		MockHttpServletRequest missingCsrfRequest = new MockHttpServletRequest("DELETE", "/api/v1/users/4");
		sessionService.startSession(missingCsrfRequest, new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"));
		MockHttpServletResponse csrfResponse = new MockHttpServletResponse();
		assertFalse(interceptor.preHandle(missingCsrfRequest, csrfResponse, handler));
		assertEquals(HttpStatus.FORBIDDEN.value(), csrfResponse.getStatus());
	}

	@Test
	void adminRouteRequiresMatchingAdminBearerTokenAndSession() throws Exception {
		stubHistoryIds();
		SessionAuthenticationInterceptor interceptor = new SessionAuthenticationInterceptor(
				sessionService, jwtTokenService, new ObjectMapper().findAndRegisterModules());
		HandlerMethod handler = new HandlerMethod(new AdminHandler(), AdminHandler.class.getMethod("list"));

		MockHttpServletRequest userRequest = new MockHttpServletRequest("GET", "/api/v1/users");
		AuthSessionResponse userSession = sessionService.startSession(userRequest,
				new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com", UserRole.USER));
		userRequest.addHeader("Authorization", "Bearer " + userSession.accessToken());
		MockHttpServletResponse userResponse = new MockHttpServletResponse();
		assertFalse(interceptor.preHandle(userRequest, userResponse, handler));
		assertEquals(HttpStatus.FORBIDDEN.value(), userResponse.getStatus());

		MockHttpServletRequest adminRequest = new MockHttpServletRequest("GET", "/api/v1/users");
		AuthSessionResponse adminSession = sessionService.startSession(adminRequest,
				new LoginResponse("AdminDemo", "Admin Demo", "admin@example.com", UserRole.ADMIN));
		adminRequest.addHeader("Authorization", "Bearer " + adminSession.accessToken());
		assertTrue(interceptor.preHandle(adminRequest, new MockHttpServletResponse(), handler));

		MockHttpServletRequest otherSessionRequest = new MockHttpServletRequest("GET", "/api/v1/users");
		AuthSessionResponse otherSession = sessionService.startSession(otherSessionRequest,
				new LoginResponse("AdminDemo", "Admin Demo", "admin@example.com", UserRole.ADMIN));
		adminRequest.removeHeader("Authorization");
		adminRequest.addHeader("Authorization", "Bearer " + otherSession.accessToken());
		MockHttpServletResponse mismatchResponse = new MockHttpServletResponse();
		assertFalse(interceptor.preHandle(adminRequest, mismatchResponse, handler));
		assertEquals(HttpStatus.UNAUTHORIZED.value(), mismatchResponse.getStatus());
	}

	public static class ProtectedHandler {
		@RequiresSession
		public void mutate() {
		}
	}

	public static class AdminHandler {
		@RequiresSession
		@RequiresRole(UserRole.ADMIN)
		public void list() {
		}
	}
}