package com.nt.user.controller;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nt.common.response.ApiResponse;
import com.nt.user.dto.LoginResponse;
import com.nt.user.entity.UserRole;
import com.nt.user.service.JwtTokenService;
import com.nt.user.service.JwtTokenService.AuthenticatedIdentity;
import com.nt.user.service.SessionService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Component
public class SessionAuthenticationInterceptor implements HandlerInterceptor, WebMvcConfigurer {

	private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");
	private final SessionService sessionService;
	private final JwtTokenService jwtTokenService;
	private final ObjectMapper objectMapper;

	public SessionAuthenticationInterceptor(
			SessionService sessionService,
			JwtTokenService jwtTokenService,
			ObjectMapper objectMapper) {
		this.sessionService = sessionService;
		this.jwtTokenService = jwtTokenService;
		this.objectMapper = objectMapper;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(this).addPathPatterns("/api/v1/**");
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
		if (!(handler instanceof HandlerMethod handlerMethod)) {
			return true;
		}
		RequiresRole roleRequirement = handlerMethod.getMethodAnnotation(RequiresRole.class);
		if (!requiresSession(handlerMethod) && roleRequirement == null) {
			return true;
		}

		HttpSession session = request.getSession(false);
		if (!sessionService.isAuthenticated(session)) {
			writeFailure(response, HttpStatus.UNAUTHORIZED, "Your session has expired or you are not signed in");
			return false;
		}

		if (roleRequirement != null && !hasRequiredRole(request, response, session, roleRequirement)) {
			return false;
		}

		if (!SAFE_METHODS.contains(request.getMethod())
				&& !sessionService.isValidCsrfToken(session, request.getHeader(sessionService.csrfHeaderName()))) {
			writeFailure(response, HttpStatus.FORBIDDEN, "The session security token is missing or invalid");
			return false;
		}

		sessionService.recordActivity(session);
		return true;
	}

	private boolean requiresSession(HandlerMethod handlerMethod) {
		Method method = handlerMethod.getMethod();
		return method.isAnnotationPresent(RequiresSession.class);
	}

	private boolean hasRequiredRole(
			HttpServletRequest request,
			HttpServletResponse response,
			HttpSession session,
			RequiresRole roleRequirement) throws IOException {
		AuthenticatedIdentity identity;
		try {
			identity = jwtTokenService.validateAuthorizationHeader(request.getHeader("Authorization"));
		} catch (JwtTokenService.InvalidAccessTokenException ex) {
			writeFailure(response, HttpStatus.UNAUTHORIZED, "A valid bearer access token is required");
			return false;
		}

		LoginResponse sessionUser = sessionService.authenticatedUser(session);
		if (sessionUser == null
				|| !identity.username().equalsIgnoreCase(sessionUser.username())
				|| !session.getId().equals(identity.sessionId())
				|| identity.role() != sessionUser.role()) {
			writeFailure(response, HttpStatus.UNAUTHORIZED, "The access token does not match the active session");
			return false;
		}

		for (UserRole requiredRole : roleRequirement.value()) {
			if (identity.role() == requiredRole) {
				return true;
			}
		}
		writeFailure(response, HttpStatus.FORBIDDEN, "Your role is not permitted to access this resource");
		return false;
	}

	private void writeFailure(HttpServletResponse response, HttpStatus status, String message) throws IOException {
		response.setStatus(status.value());
		response.setContentType("application/json");
		objectMapper.writeValue(response.getOutputStream(), ApiResponse.failure(message));
	}
}