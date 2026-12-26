package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.nt.common.exception.SupportRequestNotFoundException;
import com.nt.user.dto.SupportReplyRequest;
import com.nt.user.dto.SupportRequestCreateRequest;
import com.nt.user.entity.AccountNotificationType;
import com.nt.user.entity.SupportRequest;
import com.nt.user.entity.SupportRequestStatus;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserRegistration;
import com.nt.user.entity.UserRole;
import com.nt.user.event.AccountNotificationEvent;
import com.nt.user.repository.SupportRequestRepository;
import com.nt.user.repository.UserCredentialsRepository;

@ExtendWith(MockitoExtension.class)
class SupportRequestServiceTest {

	@Mock
	private SupportRequestRepository supportRequestRepository;
	@Mock
	private UserCredentialsRepository userCredentialsRepository;
	@Mock
	private ApplicationEventPublisher eventPublisher;
	@Mock
	private AdminAuditLogService auditLogService;

	@InjectMocks
	private SupportRequestService service;

	@Test
	void createUsesServerResolvedAccountAndStoresInitialMessage() {
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo"))
				.thenReturn(Optional.of(credentials("TaylorDemo", 7)));
		when(supportRequestRepository.save(any(SupportRequest.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		var response = service.create("TaylorDemo", UserRole.USER,
				new SupportRequestCreateRequest("Account help", "I need help with my profile."));

		assertEquals("TaylorDemo", response.requesterUsername());
		assertEquals(SupportRequestStatus.OPEN, response.status());
		assertEquals(1, response.messages().size());
		assertEquals("I need help with my profile.", response.messages().get(0).message());
		assertEquals(UserRole.USER, response.messages().get(0).authorRole());
		verify(supportRequestRepository).save(any(SupportRequest.class));
	}

	@Test
	void userCannotReadAnotherAccountsSupportRequest() {
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo"))
				.thenReturn(Optional.of(credentials("TaylorDemo", 7)));
		when(supportRequestRepository.findByIdAndRequesterUserId(42L, 7)).thenReturn(Optional.empty());

		assertThrows(SupportRequestNotFoundException.class, () -> service.findForUser("TaylorDemo", 42L));
		verify(supportRequestRepository).findByIdAndRequesterUserId(42L, 7);
	}

	@Test
	void adminStatusChangeCreatesRedactedAuditAndUserNotification() {
		SupportRequest request = request(42L, 7, "TaylorDemo", SupportRequestStatus.OPEN);
		when(supportRequestRepository.findById(42L)).thenReturn(Optional.of(request));
		when(supportRequestRepository.save(any(SupportRequest.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		var response = service.updateStatus("AdminDemo", 42L, SupportRequestStatus.IN_PROGRESS);

		assertEquals(SupportRequestStatus.IN_PROGRESS, response.status());
		verify(eventPublisher).publishEvent(new AccountNotificationEvent(7, AccountNotificationType.SUPPORT_REQUEST_UPDATED));
		verify(auditLogService).recordAction("AdminDemo", 7, "TaylorDemo", "SUPPORT_REQUEST", 42L,
				"SUPPORT_STATUS_CHANGED", "Status changed to IN_PROGRESS.");
	}

	@Test
	void closedRequestRejectsUserRepliesWithoutChangingIt() {
		when(userCredentialsRepository.findByUsernameIgnoreCase("TaylorDemo"))
				.thenReturn(Optional.of(credentials("TaylorDemo", 7)));
		SupportRequest request = request(42L, 7, "TaylorDemo", SupportRequestStatus.CLOSED);
		when(supportRequestRepository.findByIdAndRequesterUserId(42L, 7)).thenReturn(Optional.of(request));

		assertThrows(IllegalArgumentException.class,
				() -> service.replyAsUser("TaylorDemo", UserRole.USER, 42L, new SupportReplyRequest("Follow-up")));
		verify(supportRequestRepository, never()).save(any(SupportRequest.class));
		verifyNoInteractions(eventPublisher, auditLogService);
	}

	private UserCredentials credentials(String username, int userId) {
		UserRegistration user = new UserRegistration();
		user.setId(userId);
		UserCredentials credentials = new UserCredentials();
		credentials.setUsername(username);
		credentials.setUserRegistration(user);
		return credentials;
	}

	private SupportRequest request(long id, int userId, String username, SupportRequestStatus status) {
		SupportRequest request = new SupportRequest();
		request.setRequesterUserId(userId);
		request.setRequesterUsername(username);
		request.setSubject("Account help");
		request.setStatus(status);
		return request;
	}
}