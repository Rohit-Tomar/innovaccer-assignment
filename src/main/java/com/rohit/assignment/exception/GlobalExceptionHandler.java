package com.rohit.assignment.exception;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.dto.response.ErrorDetail;
import com.rohit.assignment.dto.response.GeneralResponse;
import com.rohit.assignment.enums.ErrorCode;
import com.rohit.assignment.exception.errors.ApiException;
import com.rohit.assignment.exception.errors.PageTooLargeException;
import com.rohit.assignment.util.SqlStates;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Turns every error into one format. Exception messages are never returned or logged: they can contain PHI. */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

	private final AppProperties properties;

	@ExceptionHandler(ApiException.class)
	ResponseEntity<GeneralResponse<ErrorDetail>> handleApiError(ApiException error) {
		if (error.getCode() == ErrorCode.SERVICE_BUSY) {
			return respondBusy();
		}
		return respond(error.getCode(), error.getField());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<GeneralResponse<ErrorDetail>> handleInvalidField(MethodArgumentNotValidException error) {
		String firstField = error.getBindingResult().getFieldErrors().stream()
				.map(FieldError::getField).sorted().findFirst().orElse(null);
		return respond(ErrorCode.INVALID_FIELD, firstField);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<GeneralResponse<ErrorDetail>> handleUnreadableBody(HttpMessageNotReadableException error) {
		// Without a Content-Length the size limit is hit while the JSON is being read, so it arrives wrapped here.
		boolean tooLarge = error.contains(PageTooLargeException.class);
		return respond(tooLarge ? ErrorCode.PAGE_TOO_LARGE : ErrorCode.UNREADABLE_BODY, null);
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<GeneralResponse<ErrorDetail>> handleAnythingElse(Exception error) {
		// Spring's own errors (unknown path, wrong method, wrong content type) already carry the right status.
		if (error instanceof ErrorResponse known && known.getStatusCode().is4xxClientError()) {
			return respond(known.getStatusCode(), ErrorCode.INVALID_REQUEST, null);
		}
		log.atError().addKeyValue("errorType", error.getClass().getSimpleName())
				.addKeyValue("sqlState", SqlStates.of(error)).log("Unexpected error");
		return respond(ErrorCode.INTERNAL_ERROR, null);
	}

	private ResponseEntity<GeneralResponse<ErrorDetail>> respondBusy() {
		return ResponseEntity.status(ErrorCode.SERVICE_BUSY.getStatus())
				.header(HttpHeaders.RETRY_AFTER, String.valueOf(properties.ingest().retryAfterSeconds()))
				.body(GeneralResponse.error(ErrorCode.SERVICE_BUSY, null));
	}

	private static ResponseEntity<GeneralResponse<ErrorDetail>> respond(ErrorCode code, String field) {
		return respond(code.getStatus(), code, field);
	}

	private static ResponseEntity<GeneralResponse<ErrorDetail>> respond(HttpStatusCode status, ErrorCode code, String field) {
		return ResponseEntity.status(status).body(GeneralResponse.error(code, field));
	}
}
