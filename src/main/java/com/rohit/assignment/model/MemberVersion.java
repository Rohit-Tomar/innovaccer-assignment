package com.rohit.assignment.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** A member row together with when it was exported and its content hash. */
public record MemberVersion(MemberRecord member, LocalDate snapshotDate, String contentHash) {

	public boolean hasOwnTimestamp() {
		return member.sourceUpdatedAt() != null;
	}

	/** When the vendor says this was true. v1 rows have no time of their own, so the export date counts. */
	public Instant sourceTime() {
		return hasOwnTimestamp() ? member.sourceUpdatedAt() : snapshotDate.atStartOfDay(ZoneOffset.UTC).toInstant();
	}
}
