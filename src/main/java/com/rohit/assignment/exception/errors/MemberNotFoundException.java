package com.rohit.assignment.exception.errors;

import com.rohit.assignment.enums.ErrorCode;

public class MemberNotFoundException extends ApiException {

	public MemberNotFoundException() {
		super(ErrorCode.MEMBER_NOT_FOUND);
	}
}
