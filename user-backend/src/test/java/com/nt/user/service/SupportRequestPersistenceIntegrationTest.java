package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.Date;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.nt.common.exception.SupportRequestNotFoundException;
import com.nt.user.dto.SupportReplyRequest;
import com.nt.user.dto.SupportRequestCreateRequest;
import com.nt.user.entity.SupportRequestStatus;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserRegistration;
import com.nt.user.entity.UserRole;
import com.nt.user.repository.AdminAuditLogRepository;
import com.nt.user.repository.SupportRequestRepository;
import com.nt.user.repository.UserCredentialsRepository;
import com.nt.user.repository.UserRegistrationRepository;

@DataJpaTest
@Import({SupportRequestService.class, AdminAuditLogService.class})
class SupportRequestPersistenceIntegrationTest {

	@Autowired
	private SupportRequestService supportRequestService;
	@Autowired
	private UserRegistrationRepository userRegistrationRepository;
	@Autowired
	private UserCredentialsRepository userCredentialsRepository;
	@Autowired
	private SupportRequestRepository supportRequestRepository;
	@Autowired
	private AdminAuditLogRepository auditLogRepository;

	@Test
	void requestThreadPersistsRepliesAndRemainsOwnerScoped() {
		createUser("TaylorDemo", "taylor@example.com");
		createUser("MorganDemo", "morgan@example.com");
		var created = supportRequestService.create("TaylorDemo", UserRole.USER,
				new SupportRequestCreateRequest("Account access", "I need help with account access."));

		assertEquals(1, supportRequestService.findForUser("TaylorDemo", 0, 20).requests().size());
		assertThrows(SupportRequestNotFoundException.class,
				() -> supportRequestService.findForUser("MorganDemo", created.id()));

		var adminReply = supportRequestService.replyAsAdmin("AdminDemo", UserRole.ADMIN, created.id(),
				new SupportReplyRequest("Please try signing in again."));
		assertEquals(SupportRequestStatus.WAITING_FOR_USER, adminReply.status());
		assertEquals(2, adminReply.messages().size());

		var userReply = supportRequestService.replyAsUser("TaylorDemo", UserRole.USER, created.id(),
				new SupportReplyRequest("I was able to sign in."));
		assertEquals(SupportRequestStatus.OPEN, userReply.status());
		assertEquals(3, userReply.messages().size());

		var resolved = supportRequestService.updateStatus("AdminDemo", created.id(), SupportRequestStatus.RESOLVED);
		assertEquals(SupportRequestStatus.RESOLVED, resolved.status());
		assertEquals(1, supportRequestRepository.count());
		assertEquals(2, auditLogRepository.count());
		assertTrue(auditLogRepository.findAll().stream()
				.noneMatch(entry -> entry.getSummary().contains("Please try signing in again.")));
	}

	private void createUser(String username, String email) {
		UserRegistration registration = new UserRegistration();
		registration.setFirstName(username);
		registration.setLastName("Test");
		registration.setDob(Date.from(Instant.parse("2000-01-01T00:00:00Z")));
		registration.setEmail(email);
		registration = userRegistrationRepository.saveAndFlush(registration);

		UserCredentials credentials = new UserCredentials();
		credentials.setUsername(username);
		credentials.setPassword("test-hash");
		credentials.setAuthValue("");
		credentials.setUserStatus(com.nt.user.entity.UserStatus.ACTIVE);
		credentials.setUserRegistration(registration);
		userCredentialsRepository.saveAndFlush(credentials);
	}
}