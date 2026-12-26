package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.nt.common.utils.Country;
import com.nt.common.utils.State;
import com.nt.user.dto.UserRegistrationDto;
import com.nt.user.entity.UserRegistration;
import com.nt.user.repository.CountryRepository;
import com.nt.user.repository.StateRepository;
import com.nt.user.repository.UserCredentialsRepository;
import com.nt.user.repository.UserRegistrationRepository;

@ExtendWith(MockitoExtension.class)
class UserRegistrationPasswordEncodingTest {

	@Mock
	private UserRegistrationRepository userRegistrationRepository;

	@Mock
	private UserCredentialsRepository userCredentialsRepository;

	@Mock
	private CountryRepository countryRepository;

	@Mock
	private StateRepository stateRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	@InjectMocks
	private UserRegistrationServiceImpl userRegistrationService;

	@Test
	void storesEncodedPasswordAndAddsSuffixWhenUsernameAlreadyExists() {
		when(countryRepository.findByCountryCode("AU")).thenReturn(Optional.of(org.mockito.Mockito.mock(Country.class)));
		when(stateRepository.findByStateCode("NSW")).thenReturn(Optional.of(org.mockito.Mockito.mock(State.class)));
		when(userCredentialsRepository.existsByUsernameIgnoreCase("TaylorDemo")).thenReturn(true);
		when(userCredentialsRepository.existsByUsernameIgnoreCase("TaylorDemo2")).thenReturn(false);
		when(passwordEncoder.encode(any(String.class)))
				.thenAnswer(invocation -> "encoded-" + invocation.getArgument(0));
		when(userRegistrationRepository.save(any(UserRegistration.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		UserRegistrationDto request = new UserRegistrationDto();
		request.setFirstName("Taylor");
		request.setLastName("Demo");
		request.setDob(LocalDate.of(1990, 1, 1));
		request.setEmail("taylor.demo@example.com");
		request.setGender("F");
		request.setCountryCode("AU");
		request.setStateCode("NSW");
		request.setLangId(new String[] { "12" });
		request.setPassword("test-password");

		UserRegistration created = userRegistrationService.createUser(request);

		assertEquals("TaylorDemo2", created.getUserCredentials().getUsername());
		assertEquals("encoded-test-password", created.getUserCredentials().getPassword());
		assertTrue(created.getUserCredentials().getAuthValue().matches("encoded-\\d{8}"));
		verify(passwordEncoder).encode("test-password");
	}

	@Test
	void doesNotGenerateTheConfiguredSuperAdminUsernameForARegistrant() {
		ReflectionTestUtils.setField(userRegistrationService, "configuredSuperAdminUsername", "TaylorDemo");
		when(countryRepository.findByCountryCode("AU")).thenReturn(Optional.of(org.mockito.Mockito.mock(Country.class)));
		when(stateRepository.findByStateCode("NSW")).thenReturn(Optional.of(org.mockito.Mockito.mock(State.class)));
		when(userCredentialsRepository.existsByUsernameIgnoreCase("TaylorDemo")).thenReturn(false);
		when(userCredentialsRepository.existsByUsernameIgnoreCase("TaylorDemo2")).thenReturn(false);
		when(passwordEncoder.encode(any(String.class)))
				.thenAnswer(invocation -> "encoded-" + invocation.getArgument(0));
		when(userRegistrationRepository.save(any(UserRegistration.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		UserRegistrationDto request = new UserRegistrationDto();
		request.setFirstName("Taylor");
		request.setLastName("Demo");
		request.setDob(LocalDate.of(1990, 1, 1));
		request.setEmail("taylor.demo@example.com");
		request.setGender("F");
		request.setCountryCode("AU");
		request.setStateCode("NSW");
		request.setLangId(new String[] { "12" });
		request.setPassword("test-password");

		UserRegistration created = userRegistrationService.createUser(request);

		assertEquals("TaylorDemo2", created.getUserCredentials().getUsername());
	}
}