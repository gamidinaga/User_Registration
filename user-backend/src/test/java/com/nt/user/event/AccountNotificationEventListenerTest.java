package com.nt.user.event;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.nt.user.entity.AccountNotificationType;
import com.nt.user.service.NotificationService;

@ExtendWith(MockitoExtension.class)
class AccountNotificationEventListenerTest {

	@Mock
	private NotificationService notificationService;

	@InjectMocks
	private AccountNotificationEventListener listener;

	@Test
	void notificationPersistenceFailureDoesNotEscapeTheListener() {
		AccountNotificationEvent event = new AccountNotificationEvent(7, AccountNotificationType.PROFILE_UPDATED);
		doThrow(new IllegalStateException("database unavailable"))
				.when(notificationService).createForEvent(event);

		assertDoesNotThrow(() -> listener.onAccountNotification(event));
		verify(notificationService).createForEvent(event);
	}
}