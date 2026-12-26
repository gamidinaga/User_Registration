package com.nt.user.event;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.util.Date;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.nt.user.entity.AccountNotificationType;
import com.nt.user.entity.UserRegistration;
import com.nt.user.repository.UserRegistrationRepository;
import com.nt.user.service.NotificationService;

@SpringBootTest
class AccountNotificationAsyncIntegrationTest {

	@Autowired
	private ApplicationEventPublisher eventPublisher;
	@Autowired
	private PlatformTransactionManager transactionManager;
	@Autowired
	private UserRegistrationRepository userRegistrationRepository;

	@MockitoBean
	private NotificationService notificationService;

	@Test
	void notificationWriteFailureDoesNotRollBackTheCommittedAccountTransaction() {
		doThrow(new IllegalStateException("database unavailable"))
				.when(notificationService).createForEvent(any(AccountNotificationEvent.class));

		Integer userId = new TransactionTemplate(transactionManager).execute(transactionStatus -> {
			UserRegistration registration = new UserRegistration();
			registration.setFirstName("Async");
			registration.setLastName("Notification Test");
			registration.setDob(Date.from(Instant.parse("2000-01-01T00:00:00Z")));
			registration.setEmail("async-notification-test@example.com");
			UserRegistration saved = userRegistrationRepository.saveAndFlush(registration);
			AccountNotificationEvent committedEvent = new AccountNotificationEvent(
					saved.getId(), AccountNotificationType.PROFILE_UPDATED);
			eventPublisher.publishEvent(committedEvent);
			return saved.getId();
		});

		assertNotNull(userId);
		AccountNotificationEvent expectedEvent = new AccountNotificationEvent(
				userId, AccountNotificationType.PROFILE_UPDATED);
		try {
			verify(notificationService, timeout(5_000)).createForEvent(expectedEvent);
			assertTrue(userRegistrationRepository.existsById(userId));
		} finally {
			userRegistrationRepository.deleteById(userId);
		}
	}
}