package com.rohit.assignment.model;

import java.time.Instant;
import java.util.UUID;

/**
 * A source row that was set aside. Holds no names, phones or bad values.
 *
 * @param memberId null when the row has no usable ID
 */
public record DeadLetter(String rowId, String source, String memberId, String reason, String field, UUID runId,
		Instant receivedAt) {

	@Override
	public String toString() {
		return "DeadLetter[" + source + ", " + reason + ", " + field + "]";
	}
}
