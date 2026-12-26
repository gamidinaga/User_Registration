package com.nt.user.repository;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import com.nt.user.entity.UserCredentials;
import com.nt.user.entity.UserStatus;

@DataJpaTest
class UserCredentialsRepositoryTest {

	@Autowired
	private UserCredentialsRepository userCredentialsRepository;

	@Test
	void findsUsernameIgnoringCase() {
		UserCredentials credentials = new UserCredentials();
		credentials.setUsername("TaylorDemo");
		credentials.setPassword("encoded-password");
		credentials.setUserStatus(UserStatus.ACTIVE);
		credentials.setAuthValue("activation-token");
		userCredentialsRepository.saveAndFlush(credentials);

		assertTrue(userCredentialsRepository.findByUsernameIgnoreCase("taylordemo").isPresent());
	}
}