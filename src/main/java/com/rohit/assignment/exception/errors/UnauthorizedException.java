package com.rohit.assignment.exception.errors;

import com.rohit.assignment.enums.ErrorCode;

public class UnauthorizedException extends ApiException {

	public UnauthorizedException() {
		super(ErrorCode.UNAUTHORIZED);
	}
}
