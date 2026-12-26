package com.nt.user.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.nt.user.dto.AuthSessionResponse;
import com.nt.user.dto.LoginResponse;
import com.nt.user.dto.UserSessionHistoryResponse;
import com.nt.user.entity.UserSessionHistoryStatus;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Service
public class SessionService {

	public static final String AUTHENTICATED_USER = SessionService.class.getName() + ".user";
	public static final String CSRF_TOKEN = SessionService.class.getName() + ".csrfToken";
	private static final String SESSION_HISTORY_ID = SessionService.class.getName() + ".historyId";
	private static final String LAST_ACTIVITY = SessionService.class.getName() + ".lastActivity";
	private static final String CSRF_HEADER = "X-CSRF-TOKEN";
	private static final Logger logger = LoggerFactory.getLogger(SessionService.class);

	private final Duration idleTimeout;
	private final JwtTokenService jwtTokenService;
	private final UserSessionHistoryService userSessionHistoryService;
	private final SecureRandom secureRandom = new SecureRandom();
	private final ConcurrentMap<Long, HttpSession> activeSessions = new ConcurrentHashMap<>();

	public SessionService(
			@Value("${app.session.idle-timeout:20m}") Duration idleTimeout,
			JwtTokenService jwtTokenService,
			UserSessionHistoryService userSessionHistoryService) {
		if (idleTimeout.isZero() || idleTimeout.isNegative()) {
			throw new IllegalArgumentException("Session idle timeout must be greater than zero");
		}
		this.idleTimeout = idleTimeout;
		this.jwtTokenService = jwtTokenService;
		this.userSessionHistoryService = userSessionHistoryService;
	}

	public AuthSessionResponse startSession(HttpServletRequest request, LoginResponse user) {
		HttpSession existingSession = request.getSession(false);
		if (existingSession != null) {
			invalidateSession(existingSession, UserSessionHistoryStatus.REPLACED);
		}

		HttpSession session = request.getSession(true);
		session.setMaxInactiveInterval(Math.toIntExact(idleTimeout.getSeconds()));
		session.setAttribute(AUTHENTICATED_USER, user);
		session.setAttribute(CSRF_TOKEN, generateCsrfToken());
		try {
			Long historyId = userSessionHistoryService.startSession(user.username());
			if (historyId != null) {
				session.setAttribute(SESSION_HISTORY_ID, historyId);
				activeSessions.put(historyId, session);
			}
		} catch (RuntimeException exception) {
			logger.warn("Unable to record a login session for the authenticated account");
		}
		return touch(session);
	}

	public AuthSessionResponse currentSession(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (!isAuthenticated(session)) {
			return null;
		}
		return touch(session);
	}

	public AuthSessionResponse refreshSession(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		AuthSessionResponse refreshed = touch(session);
		if (refreshed != null) {
			try {
				userSessionHistoryService.updateLastActivity(sessionHistoryId(session));
			} catch (RuntimeException exception) {
				logger.warn("Unable to update session activity history");
			}
		}
		return refreshed;
	}

	public void endSession(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			invalidateSession(session, UserSessionHistoryStatus.SIGNED_OUT);
		}
	}

	public List<UserSessionHistoryResponse> sessionHistory(HttpSession session) {
		LoginResponse user = authenticatedUser(session);
		return userSessionHistoryService.findForUser(user.username(), sessionHistoryId(session));
	}

	public boolean revokeSession(String username, long historyId, HttpSession currentSession) {
		Long currentHistoryId = sessionHistoryId(currentSession);
		if (currentHistoryId != null && currentHistoryId == historyId) {
			throw new IllegalArgumentException("The current session cannot be revoked.");
		}
		if (!userSessionHistoryService.isOwnedBy(username, historyId)) {
			return false;
		}

		HttpSession targetSession = activeSessions.get(historyId);
		if (!isAuthenticated(targetSession)) {
			activeSessions.remove(historyId);
			userSessionHistoryService.endSession(historyId, UserSessionHistoryStatus.EXPIRED);
			return false;
		}
		LoginResponse targetUser = authenticatedUser(targetSession);
		if (targetUser == null || !targetUser.username().equalsIgnoreCase(username)) {
			return false;
		}

		invalidateSession(targetSession, UserSessionHistoryStatus.REVOKED);
		return true;
	}

	public List<UserSessionHistoryResponse> sessionHistoryForAccount(int userId) {
		return userSessionHistoryService.findForAccount(userId);
	}

	public void handleSessionDestroyed(HttpSession session) {
		Long historyId = activeSessions.entrySet().stream()
				.filter(entry -> entry.getValue() == session)
				.map(Map.Entry::getKey)
				.findFirst()
				.orElse(null);
		if (historyId == null || !activeSessions.remove(historyId, session)) {
			return;
		}
		try {
			userSessionHistoryService.endSession(historyId, UserSessionHistoryStatus.EXPIRED);
		} catch (RuntimeException exception) {
			logger.warn("Unable to close expired session history");
		}
	}

	public boolean isAuthenticated(HttpSession session) {
		return session != null && session.getAttribute(AUTHENTICATED_USER) instanceof LoginResponse;
	}

	public LoginResponse authenticatedUser(HttpSession session) {
		return isAuthenticated(session) ? (LoginResponse) session.getAttribute(AUTHENTICATED_USER) : null;
	}

	public void updateAuthenticatedUser(HttpServletRequest request, LoginResponse user) {
		HttpSession session = request.getSession(false);
		if (isAuthenticated(session)) {
			session.setAttribute(AUTHENTICATED_USER, user);
		}
	}

	public boolean isValidCsrfToken(HttpSession session, String token) {
		if (session == null || token == null) {
			return false;
		}
		Object expected = session.getAttribute(CSRF_TOKEN);
		return expected instanceof String expectedToken
				&& MessageDigest.isEqual(expectedToken.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8));
	}

	public void recordActivity(HttpSession session) {
		touch(session);
	}

	public String csrfHeaderName() {
		return CSRF_HEADER;
	}

	private AuthSessionResponse touch(HttpSession session) {
		if (!isAuthenticated(session)) {
			return null;
		}
		long lastActivity = System.currentTimeMillis();
		session.setAttribute(LAST_ACTIVITY, lastActivity);
		LoginResponse user = authenticatedUser(session);
		String csrfToken = (String) session.getAttribute(CSRF_TOKEN);
		String accessToken = jwtTokenService.issueAccessToken(user, session.getId());
		return new AuthSessionResponse(user, csrfToken, lastActivity + idleTimeout.toMillis(),
				idleTimeout.toSeconds(), accessToken);
	}

	private void invalidateSession(HttpSession session, UserSessionHistoryStatus status) {
		Long historyId = sessionHistoryId(session);
		if (historyId != null) {
			activeSessions.remove(historyId, session);
			try {
				userSessionHistoryService.endSession(historyId, status);
			} catch (RuntimeException exception) {
				logger.warn("Unable to close session history");
			}
		}
		try {
			session.invalidate();
		} catch (IllegalStateException ignored) {
			// The servlet container already invalidated this session.
		}
	}

	private Long sessionHistoryId(HttpSession session) {
		if (session == null) {
			return null;
		}
		try {
			Object historyId = session.getAttribute(SESSION_HISTORY_ID);
			return historyId instanceof Long id ? id : null;
		} catch (IllegalStateException ignored) {
			return null;
		}
	}

	private String generateCsrfToken() {
		byte[] token = new byte[32];
		secureRandom.nextBytes(token);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(token);
	}
}