package com.nt.common.utils;

import java.util.Date;
import java.time.Duration;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import com.nexalog.api.Logger;
import com.nexalog.api.LoggerFactory;
import com.nt.user.entity.UserRegistration;

@Component
public class EmailUtility {

	private static final Logger logger = LoggerFactory.getLogger(EmailUtility.class);

	private static JavaMailSender mailSender;
	private static String fromAddress;

	@Value("${app.mail.from:no-reply@userregistration.local}")
	public void setFromAddress(String fromAddress) {
		EmailUtility.fromAddress = fromAddress;
	}

	@Autowired(required = false)
	public void setMailSender(JavaMailSender mailSender) {
		EmailUtility.mailSender = mailSender;
	}

	public static void sendEmailToUser(UserRegistration userRegistration, String verificationCode, Duration codeTtl) {
		logger.info("Preparing activation email for user ID: {}, email: {}",
				userRegistration.getId(), userRegistration.getEmail());

		if (mailSender == null) {
			logger.warn("JavaMailSender is not configured; skipping activation email to: {}",
					userRegistration.getEmail());
			return;
		}

		try {
			String htmlBody = buildVerificationEmail(
					userRegistration.getFirstName(),
					userRegistration.getLastName(),
					userRegistration.getUserCredentials().getUsername(),
					verificationCode,
					codeTtl
			);

			MimeMessage message = mailSender.createMimeMessage();
			MimeMessageHelper helper = new MimeMessageHelper(message, true);
			helper.setFrom(fromAddress);
			helper.setTo(userRegistration.getEmail());
			helper.setSubject("Your Email Verification Code");
			helper.setSentDate(new Date());
			helper.setText(htmlBody, true);

			mailSender.send(message);
			logger.info("Activation email sent successfully to: {}", userRegistration.getEmail());
		} catch (MessagingException | MailException e) {
			logger.error("Failed to send activation email to {}: {}", userRegistration.getEmail(), e.getMessage());
		}
	}

	public static void sendPasswordResetEmail(UserRegistration userRegistration, String resetCode, Duration codeTtl) {
		logger.info("Preparing password reset email for user ID: {}", userRegistration.getId());

		if (mailSender == null) {
			logger.warn("JavaMailSender is not configured; skipping password reset email for user ID: {}",
					userRegistration.getId());
			return;
		}

		try {
			String htmlBody = buildPasswordResetEmail(
					userRegistration.getFirstName(),
					userRegistration.getLastName(),
					resetCode,
					codeTtl
			);

			MimeMessage message = mailSender.createMimeMessage();
			MimeMessageHelper helper = new MimeMessageHelper(message, true);
			helper.setFrom(fromAddress);
			helper.setTo(userRegistration.getEmail());
			helper.setSubject("Your Password Reset Code");
			helper.setSentDate(new Date());
			helper.setText(htmlBody, true);

			mailSender.send(message);
			logger.info("Password reset email sent successfully for user ID: {}", userRegistration.getId());
		} catch (MessagingException | MailException e) {
			logger.error("Failed to send password reset email for user ID: {}", userRegistration.getId());
		}
	}

	static String buildVerificationEmail(
			String firstName, String lastName, String username, String verificationCode, Duration codeTtl) {
		String expiration = expirationText(codeTtl);
		return "<p>Hi <b>" + escapeHtml(firstName) + " " + escapeHtml(lastName) + "</b>,</p>"
				+ "<p>Your registration is successful. Enter this verification code in the app to activate your account:</p>"
				+ "<p>Your username is <b>" + escapeHtml(username)
				+ "</b>. Keep it to sign in after activating your account.</p>"
				+ "<p style='font-size:24px;font-weight:bold;letter-spacing:4px'>" + verificationCode + "</p>"
				+ "<p>This code expires in " + expiration + ". Do not share it with anyone.</p>";
	}

	static String buildPasswordResetEmail(String firstName, String lastName, String resetCode, Duration codeTtl) {
		return "<p>Hi <b>" + escapeHtml(firstName) + " " + escapeHtml(lastName) + "</b>,</p>"
				+ "<p>Enter this one-time code to reset your password:</p>"
				+ "<p style='font-size:24px;font-weight:bold;letter-spacing:4px'>" + escapeHtml(resetCode) + "</p>"
				+ "<p>This code expires in " + expirationText(codeTtl) + ". Do not share it with anyone.</p>";
	}

	private static String expirationText(Duration codeTtl) {
		return codeTtl.toMinutes() > 0
				? codeTtl.toMinutes() + " minutes"
				: codeTtl.toSeconds() + " seconds";
	}

	private static String escapeHtml(String value) {
		return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
				.replace("\"", "&quot;").replace("'", "&#39;");
	}

	@Override
	public String toString() {
		return "EmailUtility []";
	}
}
