package com.nt.user.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nt.common.exception.UserNotFoundException;
import com.nt.user.dto.NotificationResponse;
import com.nt.user.dto.NotificationReadAllResponse;
import com.nt.user.dto.NotificationUnreadCountResponse;
import com.nt.user.entity.AccountNotificationType;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserNotification;
import com.nt.user.entity.UserRegistration;
import com.nt.user.event.AccountNotificationEvent;
import com.nt.user.repository.UserCredentialsRepository;
import com.nt.user.repository.UserNotificationRepository;
import com.nt.user.repository.UserRegistrationRepository;

@Service
public class NotificationService {

	private final UserNotificationRepository notificationRepository;
	private final UserRegistrationRepository userRegistrationRepository;
	private final UserCredentialsRepository userCredentialsRepository;

	public NotificationService(
			UserNotificationRepository notificationRepository,
			UserRegistrationRepository userRegistrationRepository,
			UserCredentialsRepository userCredentialsRepository) {
		this.notificationRepository = notificationRepository;
		this.userRegistrationRepository = userRegistrationRepository;
		this.userCredentialsRepository = userCredentialsRepository;
	}

	@Transactional
	public UserNotification createForEvent(AccountNotificationEvent event) {
		NotificationContent content = contentFor(event.type());
		UserNotification notification = new UserNotification();
		notification.setRecipient(userRegistrationRepository.getReferenceById(event.recipientUserId()));
		notification.setType(event.type());
		notification.setTitle(content.title());
		notification.setMessage(content.message());
		notification.setCreatedAt(Instant.now());
		return notificationRepository.save(notification);
	}

	@Transactional(readOnly = true)
	public List<NotificationResponse> findForUser(String username, boolean unreadOnly) {
		Optional<Integer> recipientUserId = findRecipientUserId(username);
		if (recipientUserId.isEmpty()) {
			return List.of();
		}
		List<UserNotification> notifications = unreadOnly
				? notificationRepository.findAllByRecipient_IdAndReadAtIsNullOrderByCreatedAtDesc(recipientUserId.get())
				: notificationRepository.findAllByRecipient_IdOrderByCreatedAtDesc(recipientUserId.get());
		return notifications.stream().map(this::toResponse).toList();
	}

	@Transactional(readOnly = true)
	public NotificationUnreadCountResponse unreadCountForUser(String username) {
		long unreadCount = findRecipientUserId(username)
				.map(notificationRepository::countByRecipient_IdAndReadAtIsNull)
				.orElse(0L);
		return new NotificationUnreadCountResponse(unreadCount);
	}

	@Transactional
	public NotificationResponse markRead(String username, Long notificationId) {
		int recipientUserId = findRecipientUserId(username)
				.orElseThrow(() -> new UserNotFoundException("Notification not found"));
		UserNotification notification = notificationRepository.findByIdAndRecipient_Id(notificationId, recipientUserId)
				.orElseThrow(() -> new UserNotFoundException("Notification not found"));
		if (notification.getReadAt() == null) {
			notification.setReadAt(Instant.now());
			notification = notificationRepository.save(notification);
		}
		return toResponse(notification);
	}

	@Transactional
	public NotificationReadAllResponse markAllRead(String username) {
		Optional<Integer> recipientUserId = findRecipientUserId(username);
		if (recipientUserId.isEmpty()) {
			return new NotificationReadAllResponse(0);
		}
		int updatedCount = notificationRepository.markAllUnreadAsRead(recipientUserId.get(), Instant.now());
		return new NotificationReadAllResponse(updatedCount);
	}

	private Optional<Integer> findRecipientUserId(String username) {
		return userCredentialsRepository.findByUsernameIgnoreCase(username)
				.map(UserCredentials::getUserRegistration)
				.map(UserRegistration::getId);
	}

	private NotificationResponse toResponse(UserNotification notification) {
		return new NotificationResponse(notification.getId(), notification.getType(), notification.getTitle(),
				notification.getMessage(), notification.getCreatedAt(), notification.getReadAt());
	}

	private NotificationContent contentFor(AccountNotificationType type) {
		return switch (type) {
			case EMAIL_VERIFIED -> new NotificationContent(
					"Email verified", "Your email address was verified and your account is ready.");
			case PROFILE_UPDATED -> new NotificationContent(
					"Profile updated", "Your account profile was updated.");
			case PASSWORD_CHANGED -> new NotificationContent(
					"Password changed", "Your account password was changed.");
			case PASSWORD_RESET -> new NotificationContent(
					"Password reset", "Your account password was reset.");
			case ACCOUNT_ACTIVATED -> new NotificationContent(
					"Account activated", "An administrator activated your account.");
			case ADMIN_ROLE_ASSIGNED -> new NotificationContent(
					"Administrator access granted", "Administrator access was granted to your account.");
			case SUPPORT_REQUEST_UPDATED -> new NotificationContent(
					"Support request updated", "There is an update to one of your support requests.");
		};
	}

	private record NotificationContent(String title, String message) {
	}
}