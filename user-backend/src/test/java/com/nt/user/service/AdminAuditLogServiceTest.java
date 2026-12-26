package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.nt.user.dto.AdminAuditLogPageResponse;
import com.nt.user.entity.AdminAuditLogEntry;
import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserRegistration;
import com.nt.user.repository.AdminAuditLogRepository;
import com.nt.user.repository.UserCredentialsRepository;

@ExtendWith(MockitoExtension.class)
class AdminAuditLogServiceTest {

	@Mock
	private AdminAuditLogRepository auditLogRepository;
	@Mock
	private UserCredentialsRepository userCredentialsRepository;

	@InjectMocks
	private AdminAuditLogService service;

	@Test
	void savesActorAndTargetSnapshotsWithoutSensitiveValues() {
		UserRegistration actor = user(11, "AdminDemo");
		UserRegistration target = user(18, "CaseyUser");
		when(userCredentialsRepository.findByUsernameIgnoreCase("AdminDemo"))
				.thenReturn(Optional.of(actor.getUserCredentials()));
		when(auditLogRepository.save(any(AdminAuditLogEntry.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		service.recordUserAction("AdminDemo", target, "USER_UPDATED", "Changed fields: phone, email.");

		ArgumentCaptor<AdminAuditLogEntry> entryCaptor = ArgumentCaptor.forClass(AdminAuditLogEntry.class);
		verify(auditLogRepository).save(entryCaptor.capture());
		AdminAuditLogEntry entry = entryCaptor.getValue();
		assertEquals(11, entry.getActorUserId());
		assertEquals("AdminDemo", entry.getActorUsername());
		assertEquals(18, entry.getTargetUserId());
		assertEquals("CaseyUser", entry.getTargetUsername());
		assertEquals("Changed fields: phone, email.", entry.getSummary());
		assertFalse(entry.getSummary().contains("secret-value"));
	}

	@Test
	void returnsOnlyTheRequestedBoundedPage() {
		AdminAuditLogEntry entry = new AdminAuditLogEntry();
		entry.setActorUsername("AdminDemo");
		entry.setTargetType("USER");
		entry.setTargetId(18L);
		entry.setTargetUserId(18);
		entry.setTargetUsername("CaseyUser");
		entry.setAction("ROLE_ASSIGNED");
		entry.setSummary("Assigned ADMIN role.");
		entry.setOccurredAt(Instant.parse("2026-01-01T10:00:00Z"));
		PageRequest pageRequest = PageRequest.of(1, 25);
		when(auditLogRepository.findByTargetUserIdOrderByOccurredAtDescIdDesc(18, pageRequest))
				.thenReturn(new PageImpl<>(List.of(entry), pageRequest, 26));

		AdminAuditLogPageResponse response = service.findRecent(18, 1, 25);

		assertEquals(1, response.page());
		assertEquals(25, response.size());
		assertEquals(26, response.totalElements());
		assertEquals(2, response.totalPages());
		assertEquals("ROLE_ASSIGNED", response.entries().get(0).action());
		verify(auditLogRepository).findByTargetUserIdOrderByOccurredAtDescIdDesc(18, pageRequest);
	}

	private UserRegistration user(int id, String username) {
		UserRegistration user = new UserRegistration();
		user.setId(id);
		UserCredentials credentials = new UserCredentials();
		credentials.setUsername(username);
		credentials.setUserRegistration(user);
		user.setUserCredentials(credentials);
		return user;
	}
}