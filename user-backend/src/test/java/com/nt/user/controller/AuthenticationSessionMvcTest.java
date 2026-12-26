package com.nt.user.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.ArrayList;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nt.user.dto.LoginRequest;
import com.nt.user.dto.LoginResponse;
import com.nt.user.dto.NotificationReadAllResponse;
import com.nt.user.dto.NotificationResponse;
import com.nt.user.dto.NotificationUnreadCountResponse;
import com.nt.user.dto.SupportRequestPageResponse;
import com.nt.user.dto.UserPreferencesResponse;
import com.nt.user.dto.UserPreferencesUpdateRequest;
import com.nt.user.entity.AccountNotificationType;
import com.nt.user.dto.PasswordChangeRequest;
import com.nt.user.dto.UserRegistrationDto;
import com.nt.user.dto.UserRoleAssignmentResponse;
import com.nt.user.entity.UserRole;
import com.nt.user.service.AuthenticationService;
import com.nt.user.service.NotificationService;
import com.nt.user.service.SessionService;
import com.nt.user.service.SupportRequestService;
import com.nt.user.service.UserPreferencesService;
import com.nt.user.service.UserRegistrationService;

@SpringBootTest
@AutoConfigureMockMvc
class AuthenticationSessionMvcTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@MockitoBean
	private AuthenticationService authenticationService;

	@MockitoBean
	private UserRegistrationService userRegistrationService;

	@MockitoBean
	private NotificationService notificationService;

	@MockitoBean
	private SupportRequestService supportRequestService;

	@MockitoBean
	private UserPreferencesService userPreferencesService;

	@Test
	void loginActivityAndLogoutUseTheConfiguredServerSession() throws Exception {
		when(authenticationService.authenticate(any(LoginRequest.class)))
				.thenReturn(new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"));

		mockMvc.perform(get("/api/v1/users"))
				.andExpect(status().isUnauthorized());

		MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
				.header("Origin", "http://localhost:5173")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"TaylorDemo\",\"password\":\"test-password\"}"))
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Credentials", "true"))
				.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
				.andExpect(jsonPath("$.data.username").value("TaylorDemo"))
				.andExpect(jsonPath("$.data.role").value("USER"))
				.andExpect(jsonPath("$.data.accessToken").isNotEmpty())
				.andReturn();
		MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
		String csrfToken = session.getAttribute(SessionService.CSRF_TOKEN).toString();
		JsonNode loginPayload = objectMapper.readTree(loginResult.getResponse().getContentAsString());
		String accessToken = loginPayload.path("data").path("accessToken").asText();

		mockMvc.perform(get("/api/v1/users").session(session).header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/v1/admin/audit-logs")
				.session(session)
				.header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isForbidden());

		mockMvc.perform(patch("/api/v1/users/4/role")
				.session(session)
				.header("Authorization", "Bearer " + accessToken)
				.header("X-CSRF-TOKEN", csrfToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"role\":\"ADMIN\"}"))
				.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/v1/auth/session").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.idleTimeoutSeconds").value(1200));

		mockMvc.perform(post("/api/v1/auth/activity").session(session))
				.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/v1/auth/activity").session(session).header("X-CSRF-TOKEN", csrfToken))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/v1/auth/logout").session(session).header("X-CSRF-TOKEN", csrfToken))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/auth/session"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void adminBearerTokenCanReadDirectory() throws Exception {
		when(authenticationService.authenticate(any(LoginRequest.class)))
				.thenReturn(new LoginResponse("AdminDemo", "Admin Demo", "admin@example.com", UserRole.ADMIN));
		when(userRegistrationService.getAllUsers()).thenReturn(List.of());

		MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"AdminDemo\",\"password\":\"test-password\"}"))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
		String accessToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
				.path("data").path("accessToken").asText();

		mockMvc.perform(get("/api/v1/users").session(session).header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data").isArray());
		mockMvc.perform(get("/api/v1/admin/audit-logs")
				.session(session)
				.header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.entries").isArray())
				.andExpect(jsonPath("$.data.page").value(0));

		String csrfToken = session.getAttribute(SessionService.CSRF_TOKEN).toString();
		when(userRegistrationService.assignUserRole(19, UserRole.ADMIN, "AdminDemo"))
				.thenReturn(new UserRoleAssignmentResponse(19, "CaseyUser", UserRole.ADMIN));
		mockMvc.perform(patch("/api/v1/users/19/role")
				.session(session)
				.header("Authorization", "Bearer " + accessToken)
				.header("X-CSRF-TOKEN", csrfToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"role\":\"ADMIN\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.username").value("CaseyUser"))
				.andExpect(jsonPath("$.data.role").value("ADMIN"));
	}

	@Test
	void selfProfileRequiresSessionAndRefreshesJwtIdentityWithoutExposingPassword() throws Exception {
		when(authenticationService.authenticate(any(LoginRequest.class)))
				.thenReturn(new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"));
		when(userRegistrationService.getCurrentUserProfile("TaylorDemo"))
				.thenReturn(profile("TaylorDemo", "taylor@example.com"));
		when(userRegistrationService.updateCurrentUserProfile(eq("TaylorDemo"), any()))
				.thenReturn(profile("TaylorUpdated", "updated@example.com"));

		mockMvc.perform(get("/api/v1/users/me"))
				.andExpect(status().isUnauthorized());

		MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"TaylorDemo\",\"password\":\"test-password\"}"))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
		String csrfToken = session.getAttribute(SessionService.CSRF_TOKEN).toString();
		String initialAccessToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
				.path("data").path("accessToken").asText();

		mockMvc.perform(get("/api/v1/users/me").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.username").value("TaylorDemo"))
				.andExpect(jsonPath("$.data.email").value("taylor@example.com"))
				.andExpect(jsonPath("$.data.password").doesNotExist())
				.andExpect(jsonPath("$.data.passwordHash").doesNotExist());

		mockMvc.perform(put("/api/v1/users/me")
				.session(session)
				.header("Authorization", "Bearer " + initialAccessToken)
				.header("X-CSRF-TOKEN", csrfToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"TaylorUpdated\",\"email\":\"updated@example.com\",\"phone\":\"+1 555 0100\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.username").value("TaylorUpdated"))
				.andExpect(jsonPath("$.data.email").value("updated@example.com"))
				.andExpect(jsonPath("$.data.password").doesNotExist());

		MvcResult sessionResult = mockMvc.perform(get("/api/v1/auth/session").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.user.username").value("TaylorUpdated"))
				.andExpect(jsonPath("$.data.user.email").value("updated@example.com"))
				.andReturn();
		String refreshedAccessToken = objectMapper.readTree(sessionResult.getResponse().getContentAsString())
				.path("data").path("accessToken").asText();
		org.junit.jupiter.api.Assertions.assertNotEquals(initialAccessToken, refreshedAccessToken);
	}

	@Test
	void passwordChangeUsesAuthenticatedSessionAndResetRequestIsGeneric() throws Exception {
		String genericMessage = "If an account exists for that email, password reset instructions have been sent.";
		mockMvc.perform(post("/api/v1/auth/password-reset/request")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"unknown@example.com\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.message").value(genericMessage));
		mockMvc.perform(post("/api/v1/auth/password-reset/request")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"person@example.com\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.message").value(genericMessage));

		when(authenticationService.authenticate(any(LoginRequest.class)))
				.thenReturn(new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"));
		MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"TaylorDemo\",\"password\":\"test-password\"}"))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
		String csrfToken = session.getAttribute(SessionService.CSRF_TOKEN).toString();

		mockMvc.perform(post("/api/v1/auth/password/change")
				.session(session)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\":\"old-password\",\"newPassword\":\"new-password\"}"))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/v1/auth/password/change")
				.session(session)
				.header("X-CSRF-TOKEN", csrfToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\":\"old-password\",\"newPassword\":\"new-password\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.success").value(true));
		verify(authenticationService).changePassword(eq("TaylorDemo"), any(PasswordChangeRequest.class));
	}

	@Test
	void adminActivationRequiresAdminBearerTokenAndSession() throws Exception {
		when(authenticationService.authenticate(any(LoginRequest.class)))
				.thenReturn(new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com", UserRole.USER))
				.thenReturn(new LoginResponse("AdminDemo", "Admin Demo", "admin@example.com", UserRole.ADMIN));

		mockMvc.perform(patch("/api/v1/users/7/admin-activate"))
				.andExpect(status().isUnauthorized());

		MvcResult userLogin = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"TaylorDemo\",\"password\":\"test-password\"}"))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession userSession = (MockHttpSession) userLogin.getRequest().getSession(false);
		String userToken = objectMapper.readTree(userLogin.getResponse().getContentAsString())
				.path("data").path("accessToken").asText();
		String userCsrf = userSession.getAttribute(SessionService.CSRF_TOKEN).toString();
		mockMvc.perform(patch("/api/v1/users/7/admin-activate")
				.session(userSession)
				.header("Authorization", "Bearer " + userToken)
				.header("X-CSRF-TOKEN", userCsrf))
				.andExpect(status().isForbidden());

		MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"AdminDemo\",\"password\":\"test-password\"}"))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession adminSession = (MockHttpSession) adminLogin.getRequest().getSession(false);
		String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
				.path("data").path("accessToken").asText();
		String adminCsrf = adminSession.getAttribute(SessionService.CSRF_TOKEN).toString();
		when(userRegistrationService.adminActivateUser(7, "AdminDemo")).thenReturn("Account activated");

		mockMvc.perform(patch("/api/v1/users/7/admin-activate")
				.session(adminSession)
				.header("Authorization", "Bearer " + adminToken)
				.header("X-CSRF-TOKEN", adminCsrf))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.success").value(true));
	}

	@Test
	void notificationEndpointsRequireSessionAndCsrfAndKeepTheApiResponseEnvelope() throws Exception {
		when(authenticationService.authenticate(any(LoginRequest.class)))
				.thenReturn(new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"));
		NotificationResponse unread = new NotificationResponse(
				42L, AccountNotificationType.PROFILE_UPDATED, "Profile updated",
				"Your account profile was updated.", Instant.parse("2026-01-01T10:00:00Z"), null);
		when(notificationService.findForUser("TaylorDemo", true)).thenReturn(List.of(unread));
		when(notificationService.unreadCountForUser("TaylorDemo")).thenReturn(new NotificationUnreadCountResponse(1));
		when(notificationService.markRead("TaylorDemo", 42L)).thenReturn(new NotificationResponse(
				42L, AccountNotificationType.PROFILE_UPDATED, "Profile updated",
				"Your account profile was updated.", unread.createdAt(), Instant.parse("2026-01-01T10:01:00Z")));
		when(notificationService.markAllRead("TaylorDemo")).thenReturn(new NotificationReadAllResponse(1));

		mockMvc.perform(get("/api/v1/notifications"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/notifications/unread-count"))
				.andExpect(status().isUnauthorized());

		MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"TaylorDemo\",\"password\":\"test-password\"}"))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
		String csrfToken = session.getAttribute(SessionService.CSRF_TOKEN).toString();

		mockMvc.perform(get("/api/v1/notifications").param("unreadOnly", "true").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("SUCCESS"))
				.andExpect(jsonPath("$.success").value(true))
				.andExpect(jsonPath("$.data[0].id").value(42))
				.andExpect(jsonPath("$.data[0].title").value("Profile updated"))
				.andExpect(jsonPath("$.data[0].recipient").doesNotExist());
		mockMvc.perform(get("/api/v1/notifications/unread-count").session(session))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.unreadCount").value(1));

		mockMvc.perform(patch("/api/v1/notifications/42/read").session(session))
				.andExpect(status().isForbidden());
		mockMvc.perform(patch("/api/v1/notifications/42/read").session(session).header("X-CSRF-TOKEN", csrfToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.readAt").exists());
		mockMvc.perform(patch("/api/v1/notifications/read-all").session(session).header("X-CSRF-TOKEN", csrfToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.updatedCount").value(1));

		verify(notificationService).findForUser("TaylorDemo", true);
		verify(notificationService).unreadCountForUser("TaylorDemo");
		verify(notificationService).markRead("TaylorDemo", 42L);
		verify(notificationService).markAllRead("TaylorDemo");
	}

	@Test
	void sessionHistoryIsAuthenticatedAdminScopedAndCanRevokeAnotherSession() throws Exception {
		when(authenticationService.authenticate(any(LoginRequest.class)))
				.thenReturn(new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"));

		mockMvc.perform(get("/api/v1/auth/sessions"))
				.andExpect(status().isUnauthorized());

		MvcResult firstLogin = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"TaylorDemo\",\"password\":\"test-password\"}"))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession firstSession = (MockHttpSession) firstLogin.getRequest().getSession(false);
		JsonNode firstLoginPayload = objectMapper.readTree(firstLogin.getResponse().getContentAsString());
		String firstToken = firstLoginPayload.path("data").path("accessToken").asText();
		String csrfToken = firstSession.getAttribute(SessionService.CSRF_TOKEN).toString();

		mockMvc.perform(get("/api/v1/users/4/sessions")
				.session(firstSession)
				.header("Authorization", "Bearer " + firstToken))
				.andExpect(status().isForbidden());

		JsonNode historyBeforeSecondLogin = objectMapper.readTree(mockMvc.perform(get("/api/v1/auth/sessions")
				.session(firstSession))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("SUCCESS"))
				.andReturn().getResponse().getContentAsString());
		List<Long> existingHistoryIds = new ArrayList<>();
		for (JsonNode entry : historyBeforeSecondLogin.path("data")) {
			existingHistoryIds.add(entry.path("id").asLong());
		}

		MvcResult secondLogin = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"TaylorDemo\",\"password\":\"test-password\"}"))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession secondSession = (MockHttpSession) secondLogin.getRequest().getSession(false);
		JsonNode updatedHistory = objectMapper.readTree(mockMvc.perform(get("/api/v1/auth/sessions")
				.session(firstSession))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString());
		long secondHistoryId = 0;
		for (JsonNode entry : updatedHistory.path("data")) {
			long historyId = entry.path("id").asLong();
			if (!existingHistoryIds.contains(historyId)) {
				secondHistoryId = historyId;
				break;
			}
		}
		assertTrue(secondHistoryId > 0);

		mockMvc.perform(patch("/api/v1/auth/sessions/{historyId}/revoke", secondHistoryId)
				.session(firstSession)
				.header("Authorization", "Bearer " + firstToken)
				.header("X-CSRF-TOKEN", csrfToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.success").value(true));
		assertTrue(secondSession.isInvalid());
		mockMvc.perform(get("/api/v1/auth/session").session(secondSession))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void supportRequestListsRequireSessionsAndAdminQueueRequiresAdminRole() throws Exception {
		when(authenticationService.authenticate(any(LoginRequest.class))).thenReturn(
				new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"),
				new LoginResponse("AdminDemo", "Admin Demo", "admin@example.com", UserRole.ADMIN));
		SupportRequestPageResponse emptyPage = new SupportRequestPageResponse(List.of(), 0, 20, 0, 0);

		mockMvc.perform(get("/api/v1/support/requests"))
				.andExpect(status().isUnauthorized());

		MvcResult userLogin = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"TaylorDemo\",\"password\":\"test-password\"}"))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession userSession = (MockHttpSession) userLogin.getRequest().getSession(false);
		String userToken = objectMapper.readTree(userLogin.getResponse().getContentAsString())
				.path("data").path("accessToken").asText();
		when(supportRequestService.findForUser("TaylorDemo", 0, 20)).thenReturn(emptyPage);

		mockMvc.perform(get("/api/v1/support/requests")
				.session(userSession)
				.header("Authorization", "Bearer " + userToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.requests").isArray());
		mockMvc.perform(get("/api/v1/admin/support/requests")
				.session(userSession)
				.header("Authorization", "Bearer " + userToken))
				.andExpect(status().isForbidden());

		MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"AdminDemo\",\"password\":\"test-password\"}"))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession adminSession = (MockHttpSession) adminLogin.getRequest().getSession(false);
		String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
				.path("data").path("accessToken").asText();
		when(supportRequestService.findForAdmin(null, 0, 20)).thenReturn(emptyPage);

		mockMvc.perform(get("/api/v1/admin/support/requests")
				.session(adminSession)
				.header("Authorization", "Bearer " + adminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.requests").isArray());
	}

	@Test
	void preferenceApiRequiresSessionAndCsrfForUpdates() throws Exception {
		when(authenticationService.authenticate(any(LoginRequest.class)))
				.thenReturn(new LoginResponse("TaylorDemo", "Taylor Demo", "taylor@example.com"));
		mockMvc.perform(get("/api/v1/users/me/preferences"))
				.andExpect(status().isUnauthorized());

		MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"TaylorDemo\",\"password\":\"test-password\"}"))
				.andExpect(status().isOk())
				.andReturn();
		MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
		String csrfToken = session.getAttribute(SessionService.CSRF_TOKEN).toString();
		String accessToken = objectMapper.readTree(login.getResponse().getContentAsString())
				.path("data").path("accessToken").asText();
		when(userPreferencesService.findForUser("TaylorDemo"))
				.thenReturn(new UserPreferencesResponse(true, false));
		when(userPreferencesService.updateForUser("TaylorDemo", new UserPreferencesUpdateRequest(false, true)))
				.thenReturn(new UserPreferencesResponse(false, true));

		mockMvc.perform(get("/api/v1/users/me/preferences")
				.session(session)
				.header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.showUnreadBadge").value(true))
				.andExpect(jsonPath("$.data.compactLayout").value(false));
		mockMvc.perform(put("/api/v1/users/me/preferences")
				.session(session)
				.header("Authorization", "Bearer " + accessToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"showUnreadBadge\":false,\"compactLayout\":true}"))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/v1/users/me/preferences")
				.session(session)
				.header("Authorization", "Bearer " + accessToken)
				.header("X-CSRF-TOKEN", csrfToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"showUnreadBadge\":false,\"compactLayout\":true}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.showUnreadBadge").value(false))
				.andExpect(jsonPath("$.data.compactLayout").value(true));
	}

	private UserRegistrationDto profile(String username, String email) {
		UserRegistrationDto profile = new UserRegistrationDto();
		profile.setUserid(7);
		profile.setFirstName("Taylor");
		profile.setLastName("Demo");
		profile.setUsername(username);
		profile.setEmail(email);
		profile.setPhone("+1 555 0100");
		profile.setRole(UserRole.USER);
		profile.setUserStatus("ACTIVE");
		profile.setPassword("stored-hash-must-not-be-returned");
		return profile;
	}
}