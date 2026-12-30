package com.rohit.assignment.matching;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.rohit.assignment.enums.MatchDecision;
import com.rohit.assignment.model.MemberHistory;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** Splits the member IDs behind one person key into real people. */
@Component
@RequiredArgsConstructor
public class PersonGrouper {

	private final PersonMatcher matcher;

	public List<PersonGroup> group(List<MemberHistory> candidates) {
		return splitIntoPeople(candidates).stream()
				.map(person -> new PersonGroup(person, possibleDuplicates(person, candidates)))
				.toList();
	}

	private List<List<MemberHistory>> splitIntoPeople(List<MemberHistory> candidates) {
		List<MemberHistory> remaining = new ArrayList<>(candidates);
		remaining.sort(Comparator.comparing(MemberHistory::memberId)); // the result must not depend on arrival order
		List<List<MemberHistory>> people = new ArrayList<>();
		while (!remaining.isEmpty()) {
			List<MemberHistory> linked = linkedTo(remaining.get(0), remaining);
			people.addAll(mergeOrKeepApart(linked));
			remaining.removeAll(linked);
		}
		return people;
	}

	/**
	 * Alex may match both Alejandro and Alexander, who do not match each other. Then we cannot know which one is
	 * right, so nobody is merged and all of them go to review.
	 */
	private List<List<MemberHistory>> mergeOrKeepApart(List<MemberHistory> linked) {
		return allMatch(linked) ? List.of(linked) : linked.stream().map(List::of).toList();
	}

	/** Everyone who matches the start directly, or through other matching members. */
	private List<MemberHistory> linkedTo(MemberHistory start, List<MemberHistory> all) {
		Set<MemberHistory> linked = new LinkedHashSet<>(List.of(start));
		boolean foundMore = true;
		while (foundMore) {
			foundMore = linked.addAll(matchesOfAny(linked, all));
		}
		return List.copyOf(linked);
	}

	private List<MemberHistory> matchesOfAny(Set<MemberHistory> linked, List<MemberHistory> all) {
		return all.stream()
				.filter(other -> !linked.contains(other))
				.filter(other -> linked.stream().anyMatch(member -> isSamePerson(member, other)))
				.toList();
	}

	private boolean allMatch(List<MemberHistory> members) {
		return members.stream().allMatch(a -> members.stream().allMatch(b -> a == b || isSamePerson(a, b)));
	}

	private boolean isSamePerson(MemberHistory a, MemberHistory b) {
		return matcher.match(a, b) == MatchDecision.SAME;
	}

	private List<MemberHistory> possibleDuplicates(List<MemberHistory> person, List<MemberHistory> candidates) {
		return candidates.stream()
				.filter(other -> !person.contains(other))
				.filter(other -> person.stream().anyMatch(member -> matcher.match(member, other) != MatchDecision.DIFFERENT))
				.toList();
	}
}
