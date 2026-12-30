package com.rohit.assignment.mapper.source;

import java.time.LocalDate;

import com.rohit.assignment.enums.RejectReason;

public sealed interface MappingResult<T> {

	/** @param asOf the row's own date, or null when the date of the page applies */
	record Valid<T>(String memberId, T value, LocalDate asOf) implements MappingResult<T> {

		public Valid(String memberId, T value) {
			this(memberId, value, null);
		}
	}

	/** Holds the field name only, never the bad value. */
	record Rejected<T>(RejectReason reason, String field) implements MappingResult<T> {
	}
}
