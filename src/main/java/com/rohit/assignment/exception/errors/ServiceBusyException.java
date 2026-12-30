package com.rohit.assignment.exception.errors;

import com.rohit.assignment.enums.ErrorCode;

/** Too much work right now. The caller can safely send the same request again. */
public class ServiceBusyException extends ApiException {

	public ServiceBusyException() {
		super(ErrorCode.SERVICE_BUSY);
	}
}
