package com.rohit.assignment.exception;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.dto.response.ErrorDetail;
import com.rohit.assignment.dto.response.GeneralResponse;
import com.rohit.assignment.exception.errors.InvalidRequestException;
import com.rohit.assignment.exception.errors.MemberNotFoundException;
import com.rohit.assignment.exception.errors.PageTooLargeException;
import com.rohit.assignment.exception.errors.ServiceBusyException;
import com.rohit.assignment.exception.errors.UnauthorizedException;
import com.rohit.assignment.util.SqlStates;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns every error into one format. Exception messages are never returned or logged: they can contain PHI. */
@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private final String retryAfter;

	public GlobalExceptionHandler(AppProperties properties) {
		this.retryAfter = String.valueOf(properties.ingest().retryAfterSeconds());
	}

	@ExceptionHandler(InvalidRequestException.class)
	ResponseEntity<GeneralResponse<ErrorDetail>> invalid(InvalidRequestException error) {
		return respond(HttpStatus.BAD_REQUEST, "The request is not valid", error.getCode().name(), error.getField());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<GeneralResponse<ErrorDetail>> invalid(MethodArgumentNotValidException error) {
		String field = error.getBindingResult().getFieldErrors().stream().map(f -> f.getField()).sorted().findFirst().orElse(null);
		return respond(HttpStatus.BAD_REQUEST, "The request is not valid", "INVALID_FIELD", field);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<GeneralResponse<ErrorDetail>> unreadable(HttpMessageNotReadableException error) {
		// Without a Content-Length the size limit is hit while the JSON is being read, so it arrives wrapped here.
		for (Throwable cause = error.getCause(); cause != null; cause = cause.getCause()) {
			if (cause instanceof PageTooLargeException) {
				return tooLarge();
			}
		}
		return respond(HttpStatus.BAD_REQUEST, "The body is not valid JSON for this endpoint", "UNREADABLE_BODY", null);
	}

	@ExceptionHandler(PageTooLargeException.class)
	ResponseEntity<GeneralResponse<ErrorDetail>> tooLarge() {
		return respond(HttpStatus.CONTENT_TOO_LARGE, "Send a smaller page", "PAGE_TOO_LARGE", null);
	}

	@ExceptionHandler(UnauthorizedException.class)
	ResponseEntity<GeneralResponse<ErrorDetail>> unauthorized() {
		return respond(HttpStatus.UNAUTHORIZED, "A valid X-API-Key header is required", "UNAUTHORIZED", null);
	}

	@ExceptionHandler(MemberNotFoundException.class)
	ResponseEntity<GeneralResponse<ErrorDetail>> notFound() {
		return respond(HttpStatus.NOT_FOUND, "No member with this ID", "MEMBER_NOT_FOUND", null);
	}

	@ExceptionHandler(ServiceBusyException.class)
	ResponseEntity<GeneralResponse<ErrorDetail>> busy() {
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).header(HttpHeaders.RETRY_AFTER, retryAfter)
				.body(GeneralResponse.error("The service is busy. Send the same request again.", "SERVICE_BUSY", null));
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<GeneralResponse<ErrorDetail>> unexpected(Exception error) {
		// Spring's own errors (unknown path, wrong method, wrong content type) already carry the right status.
		if (error instanceof ErrorResponse known && known.getStatusCode().is4xxClientError()) {
			return respond(HttpStatus.valueOf(known.getStatusCode().value()), "The request is not valid", "INVALID_REQUEST", null);
		}
		log.atError().addKeyValue("errorType", error.getClass().getSimpleName())
				.addKeyValue("sqlState", SqlStates.of(error)).log("Unexpected error");
		return respond(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong", "INTERNAL_ERROR", null);
	}

	private static ResponseEntity<GeneralResponse<ErrorDetail>> respond(HttpStatus status, String message, String code, String field) {
		return ResponseEntity.status(status).body(GeneralResponse.error(message, code, field));
	}
}
