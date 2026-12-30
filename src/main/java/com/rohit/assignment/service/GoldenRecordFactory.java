package com.rohit.assignment.service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import com.rohit.assignment.matching.PersonGroup;
import com.rohit.assignment.model.ClaimRecord;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberVersion;
import com.rohit.assignment.model.MergeContext;
import com.rohit.assignment.rule.MergeRule;

import org.springframework.stereotype.Component;

/** Applies every merge rule to one person. Pure logic: no database and no clock. */
@Component
public class GoldenRecordFactory {

	private final List<MergeRule> rules;

	public GoldenRecordFactory(List<MergeRule> rules) {
		this.rules = rules;
	}

	public GoldenRecord build(PersonGroup person, List<ClaimRecord> claims) {
		List<MemberVersion> versions = person.members().stream().flatMap(member -> member.versions().stream()).toList();
		LocalDate newestSnapshot = versions.stream().map(MemberVersion::snapshotDate)
				.max(Comparator.naturalOrder()).orElseThrow();
		MergeContext context = new MergeContext(versions, claims, newestSnapshot,
				!person.possibleDuplicates().isEmpty(),
				person.possibleDuplicates().stream().anyMatch(MemberHistory::blocked));
		GoldenRecord.Builder golden = new GoldenRecord.Builder(person.memberIds(), newestSnapshot);
		rules.forEach(rule -> rule.apply(context, golden));
		return golden.build();
	}
}
