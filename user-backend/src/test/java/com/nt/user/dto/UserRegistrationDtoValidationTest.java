package com.nt.user.dto;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

class UserRegistrationDtoValidationTest {

	private ValidatorFactory validatorFactory;
	private Validator validator;

	@BeforeEach
	void setUp() {
		validatorFactory = Validation.buildDefaultValidatorFactory();
		validator = validatorFactory.getValidator();
	}

	@AfterEach
	void tearDown() {
		validatorFactory.close();
	}

	@Test
	void rejectsBirthDateThatIsToday() {
		UserRegistrationDto dto = validDto();
		dto.setDob(LocalDate.now());

		assertHasFieldViolation(dto, "dob");
	}

	@Test
	void requiresPhoneNumber() {
		UserRegistrationDto dto = validDto();
		dto.setPhone(" ");

		assertHasFieldViolation(dto, "phone");
	}

	@Test
	void rejectsUnsupportedGender() {
		UserRegistrationDto dto = validDto();
		dto.setGender("X");

		assertHasFieldViolation(dto, "gender");
	}

	@Test
	void rejectsPasswordLongerThanFiftyCharacters() {
		UserRegistrationDto dto = validDto();
		dto.setPassword("p".repeat(51));

		assertHasFieldViolation(dto, "password");
	}

	private UserRegistrationDto validDto() {
		UserRegistrationDto dto = new UserRegistrationDto();
		dto.setFirstName("First");
		dto.setLastName("Last");
		dto.setDob(LocalDate.now().minusDays(1));
		dto.setEmail("person@example.com");
		dto.setPhone("+91 9876543210");
		dto.setStateCode("TS");
		dto.setCountryCode("IN");
		dto.setGender("M");
		dto.setLangId(new String[] { "12" });
		dto.setPassword("pass");
		return dto;
	}

	private void assertHasFieldViolation(UserRegistrationDto dto, String field) {
		Set<ConstraintViolation<UserRegistrationDto>> violations = validator.validate(dto);
		assertTrue(violations.stream().anyMatch(violation -> violation.getPropertyPath().toString().equals(field)),
				"Expected a validation violation for " + field);
	}
}