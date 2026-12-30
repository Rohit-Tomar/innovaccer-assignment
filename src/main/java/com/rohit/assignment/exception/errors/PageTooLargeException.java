package com.rohit.assignment.exception.errors;

import com.rohit.assignment.enums.ErrorCode;

public class PageTooLargeException extends ApiException {

	public PageTooLargeException() {
		super(ErrorCode.PAGE_TOO_LARGE);
	}
}
