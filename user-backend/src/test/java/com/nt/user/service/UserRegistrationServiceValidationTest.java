package com.nt.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.nt.common.exception.RegistrationValidationException;
import com.nt.common.utils.Country;
import com.nt.common.utils.State;
import com.nt.user.dto.UserRegistrationDto;
import com.nt.user.repository.CountryRepository;
import com.nt.user.repository.StateRepository;
import com.nt.user.repository.UserRegistrationRepository;

@ExtendWith(MockitoExtension.class)
class UserRegistrationServiceValidationTest {

	@Mock
	private UserRegistrationRepository userRegistrationRepository;

	@Mock
	private CountryRepository countryRepository;

	@Mock
	private StateRepository stateRepository;

	@InjectMocks
	private UserRegistrationServiceImpl service;

	@Test
	void rejectsUnknownCountryBeforePersisting() {
		when(countryRepository.findByCountryCode("XX")).thenReturn(Optional.empty());
		when(stateRepository.findByStateCode("TS")).thenReturn(Optional.of(new State()));

		RegistrationValidationException exception = assertThrows(RegistrationValidationException.class,
				() -> service.createUser(validDto("XX", "TS", "12")));

		assertEquals("Please select a valid country", exception.getFieldErrors().get("countryCode"));
		verifyNoInteractions(userRegistrationRepository);
	}

	@Test
	void rejectsUnsupportedLanguageBeforePersisting() {
		when(countryRepository.findByCountryCode("IN")).thenReturn(Optional.of(new Country()));
		when(stateRepository.findByStateCode("TS")).thenReturn(Optional.of(new State()));

		RegistrationValidationException exception = assertThrows(RegistrationValidationException.class,
				() -> service.createUser(validDto("IN", "TS", "99")));

		assertEquals("Select only supported languages", exception.getFieldErrors().get("langId"));
		verifyNoInteractions(userRegistrationRepository);
	}

	@Test
	void rejectsUnknownStateBeforePersisting() {
		when(countryRepository.findByCountryCode("IN")).thenReturn(Optional.of(new Country()));
		when(stateRepository.findByStateCode("XX")).thenReturn(Optional.empty());

		RegistrationValidationException exception = assertThrows(RegistrationValidationException.class,
				() -> service.createUser(validDto("IN", "XX", "12")));

		assertEquals("Please select a valid state", exception.getFieldErrors().get("stateCode"));
		verifyNoInteractions(userRegistrationRepository);
	}

	private UserRegistrationDto validDto(String countryCode, String stateCode, String languageId) {
		UserRegistrationDto dto = new UserRegistrationDto();
		dto.setFirstName("First");
		dto.setLastName("Last");
		dto.setDob(LocalDate.now().minusDays(1));
		dto.setEmail("person@example.com");
		dto.setPhone("+91 9876543210");
		dto.setCountryCode(countryCode);
		dto.setStateCode(stateCode);
		dto.setGender("M");
		dto.setLangId(new String[] { languageId });
		dto.setPassword("pass");
		return dto;
	}
}