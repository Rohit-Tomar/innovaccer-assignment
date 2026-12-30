package com.rohit.assignment.dto.response;

import java.time.Instant;
import java.util.Map;

/** Counts only. Nothing here can identify a member. */
public record StatusResponse(String tenant, Counts counts, Map<String, Long> dataFlags, LastIngest lastIngest) {

	/** @param claimsWaiting claims whose member has not arrived yet */
	public record Counts(long sourceMemberIds, long goldenRecords, long mergedPeople, long possibleDuplicates, long onWorklist,
			long doNotContact, long optedOut, long deceased, long openGaps, long gapsClosedByClaims, long claimsWaiting,
			long deadLetters, long failedIngests) {
	}

	public record LastIngest(String source, String status, int received, int inserted, int refreshed, int unchanged,
			int rejected, String errorType, Instant finishedAt) {
	}
}
