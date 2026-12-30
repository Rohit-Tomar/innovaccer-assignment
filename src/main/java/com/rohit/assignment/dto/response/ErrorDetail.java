package com.rohit.assignment.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Names the field that is wrong, never its value. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorDetail(String code, String field) {
}
