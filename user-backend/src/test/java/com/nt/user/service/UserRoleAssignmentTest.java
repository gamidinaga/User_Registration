package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

import com.nt.common.exception.UserNotFoundException;
import com.nt.user.dto.UserRoleAssignmentResponse;
import com.nt.user.entity.AccountNotificationType;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserRegistration;
import com.nt.user.entity.UserRole;
import com.nt.user.event.AccountNotificationEvent;
import com.nt.user.repository.UserCredentialsRepository;
import com.nt.user.repository.UserRegistrationRepository;

@ExtendWith(MockitoExtension.class)
class UserRoleAssignmentTest {

	@Mock
	private UserRegistrationRepository userRegistrationRepository;

	@Mock
	private UserCredentialsRepository userCredentialsRepository;

	@Mock
	private ApplicationEventPublisher eventPublisher;
	@Mock
	private AdminAuditLogService auditLogService;

	@InjectMocks
	private UserRegistrationServiceImpl service;

	@Test
	void assignsAdminRoleAndPersistsCredentials() {
		UserCredentials credentials = new UserCredentials();
		credentials.setUsername("CaseyUser");
		credentials.setRole(UserRole.USER);
		UserRegistration user = new UserRegistration();
		user.setId(7);
		user.setUserCredentials(credentials);
		when(userRegistrationRepository.findById(7)).thenReturn(Optional.of(user));
		when(userCredentialsRepository.save(credentials)).thenReturn(credentials);

		UserRoleAssignmentResponse response = service.assignUserRole(7, UserRole.ADMIN);

		assertEquals(UserRole.ADMIN, credentials.getRole());
		assertEquals(new UserRoleAssignmentResponse(7, "CaseyUser", UserRole.ADMIN), response);
		verify(userCredentialsRepository).save(credentials);
		verify(eventPublisher).publishEvent(new AccountNotificationEvent(7, AccountNotificationType.ADMIN_ROLE_ASSIGNED));
		verify(auditLogService).recordUserAction(
				"SYSTEM", user, "ROLE_ASSIGNED", "Assigned ADMIN role.");
	}

	@Test
	void doesNotAllowDirectoryToAssignRegularRole() {
		assertThrows(IllegalArgumentException.class, () -> service.assignUserRole(7, UserRole.USER));

		verifyNoInteractions(userRegistrationRepository, userCredentialsRepository);
	}

	@Test
	void rejectsRoleAssignmentForMissingUser() {
		when(userRegistrationRepository.findById(404)).thenReturn(Optional.empty());

		assertThrows(UserNotFoundException.class, () -> service.assignUserRole(404, UserRole.ADMIN));

		verifyNoInteractions(userCredentialsRepository);
	}
}