package com.rohit.assignment.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** All fields are optional. Pages start at 0. */
public record WorklistSearchRequest(
		@Size(max = 100) String careManager,
		@Size(max = 20) String measure,
		@Size(max = 20) String language,
		@Min(0) @Max(1_000_000) Integer page,
		@Min(1) Integer size) {
}
