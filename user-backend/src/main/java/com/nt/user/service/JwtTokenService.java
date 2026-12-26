package com.nt.user.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nt.user.dto.LoginResponse;
import com.nt.user.entity.UserRole;

@Service
public class JwtTokenService {

	private static final Logger logger = LoggerFactory.getLogger(JwtTokenService.class);
	private static final String ISSUER = "user-registration";
	private static final String HEADER = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9";
	private static final String AUTHORIZATION_PREFIX = "Bearer ";
	private static final int MAX_TOKEN_LENGTH = 8192;
	private static final Base64.Encoder BASE64_ENCODER = Base64.getUrlEncoder().withoutPadding();
	private static final Base64.Decoder BASE64_DECODER = Base64.getUrlDecoder();

	private final ObjectMapper objectMapper;
	private final byte[] signingKey;
	private final Duration accessTokenTtl;
	private final SecureRandom secureRandom = new SecureRandom();

	public JwtTokenService(
			ObjectMapper objectMapper,
			@Value("${app.auth.jwt.secret:}") String configuredSecret,
			@Value("${app.auth.jwt.access-token-ttl:20m}") Duration accessTokenTtl) {
		this.objectMapper = objectMapper;
		if (accessTokenTtl.isZero() || accessTokenTtl.isNegative()) {
			throw new IllegalArgumentException("JWT access-token lifetime must be greater than zero");
		}
		this.accessTokenTtl = accessTokenTtl;
		if (configuredSecret == null || configuredSecret.isBlank()) {
			this.signingKey = new byte[32];
			secureRandom.nextBytes(this.signingKey);
			logger.warn("APP_JWT_SECRET is not configured; using a temporary random signing key for this backend process");
		} else {
			this.signingKey = configuredSecret.getBytes(StandardCharsets.UTF_8);
			if (this.signingKey.length < 32) {
				throw new IllegalArgumentException("APP_JWT_SECRET must contain at least 32 UTF-8 bytes");
			}
		}
	}

	public String issueAccessToken(LoginResponse user, String sessionId) {
		return issueAccessToken(user, sessionId, Instant.now());
	}

	String issueAccessToken(LoginResponse user, String sessionId, Instant issuedAt) {
		if (user == null || user.role() == null || sessionId == null || sessionId.isBlank()) {
			throw new IllegalArgumentException("A user role and session ID are required to issue an access token");
		}

		Map<String, Object> claims = new LinkedHashMap<>();
		claims.put("iss", ISSUER);
		claims.put("sub", user.username());
		claims.put("role", user.role().name());
		claims.put("sid", sessionId);
		claims.put("iat", issuedAt.getEpochSecond());
		claims.put("exp", issuedAt.plus(accessTokenTtl).getEpochSecond());
		claims.put("jti", UUID.randomUUID().toString());

		try {
			String payload = BASE64_ENCODER.encodeToString(objectMapper.writeValueAsBytes(claims));
			String unsignedToken = HEADER + "." + payload;
			return unsignedToken + "." + BASE64_ENCODER.encodeToString(sign(unsignedToken));
		} catch (IOException | GeneralSecurityException ex) {
			throw new IllegalStateException("Could not issue an access token", ex);
		}
	}

	public AuthenticatedIdentity validateAuthorizationHeader(String authorizationHeader) {
		if (authorizationHeader == null
				|| authorizationHeader.length() <= AUTHORIZATION_PREFIX.length()
				|| !authorizationHeader.regionMatches(true, 0, AUTHORIZATION_PREFIX, 0, AUTHORIZATION_PREFIX.length())) {
			throw new InvalidAccessTokenException();
		}

		String token = authorizationHeader.substring(AUTHORIZATION_PREFIX.length()).trim();
		if (token.isEmpty() || token.length() > MAX_TOKEN_LENGTH) {
			throw new InvalidAccessTokenException();
		}

		String[] parts = token.split("\\.", -1);
		if (parts.length != 3 || parts[0].isEmpty() || parts[1].isEmpty() || parts[2].isEmpty()) {
			throw new InvalidAccessTokenException();
		}

		try {
			byte[] suppliedSignature = BASE64_DECODER.decode(parts[2]);
			byte[] expectedSignature = sign(parts[0] + "." + parts[1]);
			if (!MessageDigest.isEqual(expectedSignature, suppliedSignature)) {
				throw new InvalidAccessTokenException();
			}

			JsonNode header = objectMapper.readTree(BASE64_DECODER.decode(parts[0]));
			if (!"HS256".equals(header.path("alg").asText())
					|| !"JWT".equals(header.path("typ").asText())) {
				throw new InvalidAccessTokenException();
			}

			JsonNode claims = objectMapper.readTree(BASE64_DECODER.decode(parts[1]));
			String username = claims.path("sub").asText();
			String sessionId = claims.path("sid").asText();
			String roleName = claims.path("role").asText();
			long expiresAt = claims.path("exp").asLong(0);
			long issuedAt = claims.path("iat").asLong(Long.MAX_VALUE);
			long now = Instant.now().getEpochSecond();
			if (!ISSUER.equals(claims.path("iss").asText())
					|| username.isBlank()
					|| sessionId.isBlank()
					|| expiresAt <= now
					|| issuedAt > now) {
				throw new InvalidAccessTokenException();
			}

			return new AuthenticatedIdentity(username, UserRole.valueOf(roleName), sessionId);
		} catch (IOException | GeneralSecurityException | IllegalArgumentException ex) {
			throw new InvalidAccessTokenException();
		}
	}

	private byte[] sign(String content) throws GeneralSecurityException {
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
		return mac.doFinal(content.getBytes(StandardCharsets.US_ASCII));
	}

	public record AuthenticatedIdentity(String username, UserRole role, String sessionId) {
	}

	public static final class InvalidAccessTokenException extends RuntimeException {
		private static final long serialVersionUID = 1L;

		private InvalidAccessTokenException() {
			super("Invalid access token");
		}
	}
}