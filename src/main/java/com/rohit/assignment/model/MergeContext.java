package com.rohit.assignment.model;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Everything the merge rules may look at. A new kind of input is added here, so rule signatures never change.
 *
 * @param members every saved version of every member ID of this person
 */
public record MergeContext(List<MemberVersion> members, List<ClaimRecord> claims, LocalDate snapshotDate,
		boolean possibleDuplicate, boolean possibleDuplicateBlocked) {

	/** The first filled value, newest contact first. Null when every row left it blank. */
	public <T> T best(Function<MemberRecord, T> field) {
		return MemberHistory.best(members, field);
	}

	/** The row that comes first in the given order, such as MemberHistory.NEWEST_SOURCE_FIRST. */
	public MemberRecord newest(Comparator<MemberVersion> newestFirst) {
		return members.stream().min(newestFirst).orElseThrow().member();
	}

	/** The latest logged call of the best row that has one. Null when nobody ever called. */
	public MemberRecord lastContacted() {
		return best(member -> member.lastContactAt() == null ? null : member);
	}

	/** Taken from the export, not from today: otherwise closed gaps would reopen every 1 January. */
	public int measureYear() {
		return snapshotDate.getYear();
	}
}
