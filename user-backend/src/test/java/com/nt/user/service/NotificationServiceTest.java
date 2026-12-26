package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

	@Mock
	private UserNotificationRepository notificationRepository;
	@Mock
	private UserRegistrationRepository userRegistrationRepository;
	@Mock
	private UserCredentialsRepository userCredentialsRepository;

	@InjectMocks
	private NotificationService notificationService;

	@Test
	void createsARecipientScopedNotificationWithSafeFixedContent() {
		UserRegistration recipient = new UserRegistration();
		recipient.setId(7);
		when(userRegistrationRepository.getReferenceById(7)).thenReturn(recipient);
		when(notificationRepository.save(any(UserNotification.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		UserNotification notification = notificationService.createForEvent(
				new AccountNotificationEvent(7, AccountNotificationType.EMAIL_VERIFIED));

		assertEquals(recipient, notification.getRecipient());
		assertEquals(AccountNotificationType.EMAIL_VERIFIED, notification.getType());
		assertEquals("Email verified", notification.getTitle());
		assertEquals("Your email address was verified and your account is ready.", notification.getMessage());
		assertFalse(notification.getMessage().contains("code"));
		assertNotNull(notification.getCreatedAt());
		verify(notificationRepository).save(notification);
	}

	@Test
	void listsAndCountsNotificationsUsingTheAuthenticatedAccountId() {
		UserCredentials credentials = credentialsForUser(7);
		UserNotification notification = notification(AccountNotificationType.PROFILE_UPDATED, null);
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo")).thenReturn(Optional.of(credentials));
		when(notificationRepository.findAllByRecipient_IdOrderByCreatedAtDesc(7)).thenReturn(List.of(notification));
		when(notificationRepository.findAllByRecipient_IdAndReadAtIsNullOrderByCreatedAtDesc(7))
				.thenReturn(List.of(notification));
		when(notificationRepository.countByRecipient_IdAndReadAtIsNull(7)).thenReturn(1L);

		List<NotificationResponse> all = notificationService.findForUser("TaylorDemo", false);
		List<NotificationResponse> unread = notificationService.findForUser("TaylorDemo", true);

		assertEquals(1, all.size());
		assertEquals(1, unread.size());
		assertEquals(1L, notificationService.unreadCountForUser("TaylorDemo").unreadCount());
		verify(notificationRepository).findAllByRecipient_IdOrderByCreatedAtDesc(7);
		verify(notificationRepository).findAllByRecipient_IdAndReadAtIsNullOrderByCreatedAtDesc(7);
		verify(notificationRepository).countByRecipient_IdAndReadAtIsNull(7);
	}

	@Test
	void markingReadIsRecipientScopedAndReadAllReturnsTheUpdatedCount() {
		UserCredentials credentials = credentialsForUser(7);
		UserNotification notification = notification(AccountNotificationType.PROFILE_UPDATED, null);
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo")).thenReturn(Optional.of(credentials));
		when(notificationRepository.findByIdAndRecipient_Id(12L, 7)).thenReturn(Optional.of(notification));
		when(notificationRepository.save(notification)).thenReturn(notification);
		when(notificationRepository.markAllUnreadAsRead(org.mockito.ArgumentMatchers.eq(7), any(Instant.class)))
				.thenReturn(2);

		NotificationResponse result = notificationService.markRead("TaylorDemo", 12L);
		assertNotNull(result.readAt());
		assertEquals(2, notificationService.markAllRead("TaylorDemo").updatedCount());

		when(notificationRepository.findByIdAndRecipient_Id(12L, 8)).thenReturn(Optional.empty());
		UserCredentials otherCredentials = credentialsForUser(8);
		when(userCredentialsRepository.findByUsernameIgnoreCase("MorganDemo")).thenReturn(Optional.of(otherCredentials));
		assertThrows(UserNotFoundException.class, () -> notificationService.markRead("MorganDemo", 12L));
		verify(notificationRepository).findByIdAndRecipient_Id(12L, 8);
		verify(notificationRepository, times(1)).save(notification);
	}

	private UserCredentials credentialsForUser(int userId) {
		UserRegistration registration = new UserRegistration();
		registration.setId(userId);
		UserCredentials credentials = new UserCredentials();
		credentials.setUsername(userId == 7 ? "TaylorDemo" : "MorganDemo");
		credentials.setUserRegistration(registration);
		return credentials;
	}

	private UserNotification notification(AccountNotificationType type, Instant readAt) {
		UserNotification notification = new UserNotification();
		notification.setType(type);
		notification.setTitle("Profile updated");
		notification.setMessage("Your account profile was updated.");
		notification.setCreatedAt(Instant.now());
		notification.setReadAt(readAt);
		return notification;
	}
}