package com.rohit.assignment.dto.response;

import com.rohit.assignment.enums.ResponseStatus;

/** The one shape of every business response, including errors. */
public record GeneralResponse<T>(ResponseStatus status, String message, T detail) {

	public static <T> GeneralResponse<T> success(String message, T detail) {
		return new GeneralResponse<>(ResponseStatus.SUCCESS, message, detail);
	}

	public static GeneralResponse<ErrorDetail> error(String message, String code, String field) {
		return new GeneralResponse<>(ResponseStatus.ERROR, message, new ErrorDetail(code, field));
	}
}
