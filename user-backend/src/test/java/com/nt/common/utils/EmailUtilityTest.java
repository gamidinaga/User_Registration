package com.nt.common.utils;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EmailUtilityTest {

	@Test
	void emailContainsUsernameAndCodeAndNoClickableActivationLink() {
		String email = EmailUtility.buildVerificationEmail(
				"Taylor", "Demo", "TaylorDemo", "00123456", Duration.ofMinutes(10));

		assertTrue(email.contains("Your username is <b>TaylorDemo</b>"));
		assertTrue(email.contains("00123456"));
		assertTrue(email.contains("Enter this verification code in the app"));
		assertFalse(email.contains("<a "));
		assertFalse(email.contains("href="));
		assertFalse(email.contains("/activate?"));
	}

	@Test
	void emailEscapesUsernameHtml() {
		String email = EmailUtility.buildVerificationEmail(
				"Taylor", "Demo", "Taylor<script>", "00123456", Duration.ofMinutes(10));

		assertTrue(email.contains("Taylor&lt;script&gt;"));
		assertFalse(email.contains("<script>"));
	}
}