package com.rohit.assignment.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;

/** Every error a caller can get, with its HTTP status and message in one place. */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {
	INVALID_FIELD(HttpStatus.BAD_REQUEST, "The request is not valid"),
	INVALID_REQUEST(HttpStatus.BAD_REQUEST, "The request is not valid"),
	UNKNOWN_SCHEMA_VERSION(HttpStatus.BAD_REQUEST, "The request is not valid"),
	SCHEMA_VERSION_OFF(HttpStatus.BAD_REQUEST, "This export version is switched off"),
	UNKNOWN_MEASURE(HttpStatus.BAD_REQUEST, "The request is not valid"),
	PAGE_SIZE_TOO_LARGE(HttpStatus.BAD_REQUEST, "The request is not valid"),
	UNREADABLE_BODY(HttpStatus.BAD_REQUEST, "The body is not valid JSON for this endpoint"),
	UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "A valid API key is required"),
	MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "No member with this ID"),
	PAGE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "Send a smaller page"),
	SERVICE_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "The service is busy. Send the same request again."),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong");

	private final HttpStatus status;
	private final String message;
}
