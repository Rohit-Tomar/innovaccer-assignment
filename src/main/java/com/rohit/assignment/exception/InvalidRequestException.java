package com.rohit.assignment.exception;

/** The caller sent something we cannot accept. Carries a code and field name, never the value. */
public class InvalidRequestException extends RuntimeException {

	private final String field;

	public InvalidRequestException(String code, String field) {
		super(code);
		this.field = field;
	}

	public String field() {
		return field;
	}
}
