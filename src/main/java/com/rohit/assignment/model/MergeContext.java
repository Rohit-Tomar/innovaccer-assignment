package com.rohit.assignment.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Everything the merge rules may look at. A new kind of input is added here, so rule signatures never change.
 *
 * @param members every saved version of every member ID of this person
 */
public record MergeContext(List<MemberVersion> members, List<ClaimRecord> claims, LocalDate snapshotDate,
		boolean possibleDuplicate, boolean possibleDuplicateBlocked) {

	/** Taken from the export, not from today: otherwise closed gaps would reopen every 1 January. */
	public int measureYear() {
		return snapshotDate.getYear();
	}
}
