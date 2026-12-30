package com.rohit.assignment.exception.errors;

import com.rohit.assignment.enums.ErrorCode;

import lombok.Getter;

/** Base of all our errors. Carries a code and a field name, never the bad value: it could be PHI. */
@Getter
public abstract class ApiException extends RuntimeException {

	private final ErrorCode code;
	private final String field;

	protected ApiException(ErrorCode code) {
		this(code, null);
	}

	protected ApiException(ErrorCode code, String field) {
		super(code.name());
		this.code = code;
		this.field = field;
	}
}
