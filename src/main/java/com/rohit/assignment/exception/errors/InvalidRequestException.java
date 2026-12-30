package com.rohit.assignment.exception.errors;

import com.rohit.assignment.enums.ErrorCode;

/** The caller sent something we cannot accept. */
public class InvalidRequestException extends ApiException {

	public InvalidRequestException(ErrorCode code, String field) {
		super(code, field);
	}
}
