package com.rohit.assignment.matching;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import com.rohit.assignment.model.MemberHistory;

/** Member IDs that are one real person, plus other people who might be the same but need a human review. */
public record PersonGroup(List<MemberHistory> members, List<MemberHistory> possibleDuplicates) {

	public Set<String> memberIds() {
		return members.stream().map(MemberHistory::memberId).collect(Collectors.toCollection(TreeSet::new));
	}

	public Set<String> possibleDuplicateIds() {
		return possibleDuplicates.stream().map(MemberHistory::memberId).collect(Collectors.toCollection(TreeSet::new));
	}

	@Override
	public String toString() {
		return "PersonGroup[hidden]";
	}
}
