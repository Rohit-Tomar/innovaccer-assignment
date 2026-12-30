package com.rohit.assignment.matching;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.rohit.assignment.enums.MatchDecision;
import com.rohit.assignment.model.MemberHistory;

import org.springframework.stereotype.Component;

/** Splits the member IDs behind one person key into real people. */
@Component
public class PersonGrouper {

	private final PersonMatcher matcher;

	public PersonGrouper(PersonMatcher matcher) {
		this.matcher = matcher;
	}

	public List<PersonGroup> group(List<MemberHistory> candidates) {
		List<MemberHistory> remaining = new ArrayList<>(candidates);
		remaining.sort(Comparator.comparing(MemberHistory::memberId)); // the result must not depend on arrival order
		List<List<MemberHistory>> people = new ArrayList<>();
		while (!remaining.isEmpty()) {
			List<MemberHistory> linked = linkedTo(remaining.get(0), remaining);
			remaining.removeAll(linked);
			// Alex may match both Alejandro and Alexander, who do not match each other. Then we cannot know which
			// one is right, so nobody is merged and all of them go to review.
			if (allMatch(linked)) {
				people.add(linked);
			}
			else {
				linked.forEach(member -> people.add(List.of(member)));
			}
		}
		return people.stream().map(person -> new PersonGroup(person, possibleDuplicates(person, candidates))).toList();
	}

	private List<MemberHistory> linkedTo(MemberHistory start, List<MemberHistory> all) {
		Set<MemberHistory> linked = new LinkedHashSet<>(List.of(start));
		boolean grew = true;
		while (grew) {
			grew = false;
			for (MemberHistory other : all) {
				if (!linked.contains(other)
						&& linked.stream().anyMatch(member -> matcher.match(member, other) == MatchDecision.SAME)) {
					linked.add(other);
					grew = true;
				}
			}
		}
		return List.copyOf(linked);
	}

	private boolean allMatch(List<MemberHistory> members) {
		return members.stream().allMatch(a -> members.stream()
				.allMatch(b -> a == b || matcher.match(a, b) == MatchDecision.SAME));
	}

	private List<MemberHistory> possibleDuplicates(List<MemberHistory> person, List<MemberHistory> candidates) {
		return candidates.stream()
				.filter(other -> !person.contains(other))
				.filter(other -> person.stream().anyMatch(member -> matcher.match(member, other) != MatchDecision.DIFFERENT))
				.toList();
	}
}
