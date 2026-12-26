package com.nt.user.event;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.nexalog.api.Logger;
import com.nexalog.api.LoggerFactory;
import com.nt.user.service.NotificationService;

@Component
public class AccountNotificationEventListener {

	private static final Logger logger = LoggerFactory.getLogger(AccountNotificationEventListener.class);
	private final NotificationService notificationService;

	public AccountNotificationEventListener(NotificationService notificationService) {
		this.notificationService = notificationService;
	}

	@Async("notificationTaskExecutor")
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onAccountNotification(AccountNotificationEvent event) {
		try {
			notificationService.createForEvent(event);
		} catch (RuntimeException exception) {
			logger.warn("Unable to persist account notification of type {}", event.type());
		}
	}
}