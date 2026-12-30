package com.rohit.assignment.enums;

import java.util.Optional;
import java.util.stream.Stream;

/** The state of a care gap in the v2 export. */
public enum GapStatus {

	OPEN, CLOSED;

	public static Optional<GapStatus> of(String text) {
		return Stream.of(values()).filter(status -> status.name().equalsIgnoreCase(text)).findFirst();
	}
}
