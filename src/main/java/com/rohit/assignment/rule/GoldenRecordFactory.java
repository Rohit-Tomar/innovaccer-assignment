package com.rohit.assignment.rule;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import com.rohit.assignment.matching.PersonGroup;
import com.rohit.assignment.model.ClaimRecord;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberVersion;
import com.rohit.assignment.model.MergeContext;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** Applies every merge rule to one person. Pure logic: no database and no clock. */
@Component
@RequiredArgsConstructor
public class GoldenRecordFactory {

	private final List<MergeRule> rules;

	public GoldenRecord build(PersonGroup person, List<ClaimRecord> claims) {
		MergeContext context = contextOf(person, claims);
		List<String> memberIds = List.copyOf(person.memberIds()); // already sorted
		GoldenRecord.Builder golden = GoldenRecord.builder()
				.primaryMemberId(memberIds.get(0))
				.memberIds(memberIds)
				.snapshotDate(context.snapshotDate());
		rules.forEach(rule -> rule.apply(context, golden));
		return golden.build();
	}

	private static MergeContext contextOf(PersonGroup person, List<ClaimRecord> claims) {
		List<MemberVersion> versions = person.members().stream().flatMap(member -> member.versions().stream()).toList();
		List<MemberHistory> duplicates = person.possibleDuplicates();
		return new MergeContext(versions, claims, newestSnapshotDate(versions), !duplicates.isEmpty(),
				duplicates.stream().anyMatch(MemberHistory::blocked));
	}

	private static LocalDate newestSnapshotDate(List<MemberVersion> versions) {
		return versions.stream().map(MemberVersion::snapshotDate).max(Comparator.naturalOrder()).orElseThrow();
	}
}
