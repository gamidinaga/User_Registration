package com.nt.common.exception;

public class SupportRequestNotFoundException extends RuntimeException {

	public SupportRequestNotFoundException() {
		super("Support request was not found");
	}
}