package com.rohit.assignment.mapper.source;

import com.rohit.assignment.enums.RejectReason;

public sealed interface MappingResult<T> {

	record Valid<T>(String memberId, T value) implements MappingResult<T> {
	}

	/** Holds the field name only, never the bad value. */
	record Rejected<T>(RejectReason reason, String field) implements MappingResult<T> {
	}
}
