package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.nt.common.exception.UserNotFoundException;
import com.nt.user.dto.NotificationResponse;
import com.nt.user.entity.AccountNotificationType;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserNotification;
import com.nt.user.entity.UserRegistration;
import com.nt.user.event.AccountNotificationEvent;
import com.nt.user.repository.UserCredentialsRepository;
import com.nt.user.repository.UserNotificationRepository;
import com.nt.user.repository.UserRegistrationRepository;

@DataJpaTest
@Import(NotificationService.class)
class NotificationPersistenceIntegrationTest {

	@Autowired
	private NotificationService notificationService;
	@Autowired
	private UserRegistrationRepository userRegistrationRepository;
	@Autowired
	private UserCredentialsRepository userCredentialsRepository;
	@Autowired
	private UserNotificationRepository notificationRepository;

	@Test
	void inboxCountsAndReadOperationsAreIsolatedByRecipient() {
		UserRegistration taylor = createRegisteredUser("TaylorDemo", "taylor@example.com");
		UserRegistration morgan = createRegisteredUser("MorganDemo", "morgan@example.com");
		UserNotification taylorFirst = createNotification(taylor, AccountNotificationType.EMAIL_VERIFIED);
		UserNotification taylorSecond = createNotification(taylor, AccountNotificationType.PROFILE_UPDATED);
		UserNotification morganFirst = createNotification(morgan, AccountNotificationType.PASSWORD_CHANGED);

		List<NotificationResponse> taylorInbox = notificationService.findForUser("TaylorDemo", false);
		List<NotificationResponse> taylorUnread = notificationService.findForUser("TaylorDemo", true);
		assertEquals(2, taylorInbox.size());
		assertEquals(2, taylorUnread.size());
		assertEquals(1, notificationService.unreadCountForUser("MorganDemo").unreadCount());

		notificationService.markRead("TaylorDemo", taylorFirst.getId());
		assertEquals(1, notificationService.unreadCountForUser("TaylorDemo").unreadCount());
		assertThrows(UserNotFoundException.class,
				() -> notificationService.markRead("TaylorDemo", morganFirst.getId()));

		assertEquals(1, notificationService.markAllRead("TaylorDemo").updatedCount());
		assertEquals(0, notificationService.unreadCountForUser("TaylorDemo").unreadCount());
		assertEquals(1, notificationService.unreadCountForUser("MorganDemo").unreadCount());
		assertEquals(0, notificationRepository.countByRecipient_IdAndReadAtIsNull(taylor.getId()));
		assertEquals(1, notificationRepository.countByRecipient_IdAndReadAtIsNull(morgan.getId()));
		assertEquals(2, notificationService.findForUser("TaylorDemo", false).size());
		assertEquals(0, notificationService.findForUser("TaylorDemo", true).size());
	}

	private UserRegistration createRegisteredUser(String username, String email) {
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
		return registration;
	}

	private UserNotification createNotification(UserRegistration recipient, AccountNotificationType type) {
		return notificationService.createForEvent(new AccountNotificationEvent(recipient.getId(), type));
	}
}