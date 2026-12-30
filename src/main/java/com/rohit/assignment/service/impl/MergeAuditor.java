package com.rohit.assignment.service.impl;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

import com.rohit.assignment.enums.MergeDecision;
import com.rohit.assignment.enums.MergeReason;
import com.rohit.assignment.matching.PersonGroup;
import com.rohit.assignment.model.MemberIdentity;
import com.rohit.assignment.repository.MergeAuditRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** Writes down which member IDs were split, merged, or need a human to look at them. */
@Component
@RequiredArgsConstructor
class MergeAuditor {

	private final MergeAuditRepository audit;

	void audit(String tenantId, UUID runId, List<MemberIdentity> before, List<PersonGroup> people) {
		splitGroups(before, people).forEach(memberIds -> audit.saveIfChanged(tenantId, runId, memberIds,
				MergeDecision.SPLIT, MergeReason.NO_LONGER_MATCHES));
		mergedGroups(people).forEach(memberIds -> audit.saveIfChanged(tenantId, runId, memberIds,
				MergeDecision.MERGED, MergeReason.PERSON_KEY_NAME_AND_SAME_CALL));
		groupsToReview(people).forEach(memberIds -> audit.saveIfChanged(tenantId, runId, memberIds,
				MergeDecision.REVIEW, MergeReason.PERSON_KEY_AND_NAME_ONLY));
	}

	/** Member IDs that were one person before and are not together any more. */
	private static List<Set<String>> splitGroups(List<MemberIdentity> before, List<PersonGroup> people) {
		List<Set<String>> current = people.stream().map(PersonGroup::memberIds).toList();
		return groupsBefore(before).stream()
				.filter(group -> group.size() > 1)
				.filter(group -> current.stream().noneMatch(person -> person.containsAll(group)))
				.toList();
	}

	private static Collection<Set<String>> groupsBefore(List<MemberIdentity> before) {
		return before.stream()
				.collect(Collectors.groupingBy(MemberIdentity::primaryMemberId,
						Collectors.mapping(MemberIdentity::memberId, Collectors.toSet())))
				.values();
	}

	private static List<Set<String>> mergedGroups(List<PersonGroup> people) {
		return people.stream().map(PersonGroup::memberIds).filter(memberIds -> memberIds.size() > 1).toList();
	}

	/** Two possible duplicates point at each other, so the same group shows up twice; distinct keeps one. */
	private static List<Set<String>> groupsToReview(List<PersonGroup> people) {
		return people.stream()
				.filter(person -> !person.possibleDuplicates().isEmpty())
				.map(MergeAuditor::withPossibleDuplicates)
				.distinct()
				.toList();
	}

	private static Set<String> withPossibleDuplicates(PersonGroup person) {
		Set<String> memberIds = new TreeSet<>(person.memberIds());
		memberIds.addAll(person.possibleDuplicateIds());
		return memberIds;
	}
}
