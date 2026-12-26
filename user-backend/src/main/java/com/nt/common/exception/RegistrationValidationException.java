package com.nt.common.exception;

import java.util.Map;

public class RegistrationValidationException extends RuntimeException {

	private static final long serialVersionUID = 1L;
	private final Map<String, String> fieldErrors;

	public RegistrationValidationException(Map<String, String> fieldErrors) {
		super("Validation failed for one or more fields");
		this.fieldErrors = Map.copyOf(fieldErrors);
	}

	public Map<String, String> getFieldErrors() {
		return fieldErrors;
	}
}