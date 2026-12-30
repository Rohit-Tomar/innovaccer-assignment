package com.rohit.assignment.matching;

import java.util.Collections;

import com.rohit.assignment.enums.MatchDecision;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberRecord;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** Compares two member IDs that already share a person key (last name, birth year, phone). */
@Component
@RequiredArgsConstructor
public class PersonMatcher {

	private final NicknameDictionary nicknames;

	public MatchDecision match(MemberHistory a, MemberHistory b) {
		if (!haveCompatibleNames(a, b)) {
			return MatchDecision.DIFFERENT; // for example, family members sharing a phone
		}
		// A similar name is not enough to mix two people's health data. We also need the same logged call.
		return !haveDifferentSex(a, b) && shareACall(a, b) ? MatchDecision.SAME : MatchDecision.REVIEW;
	}

	private boolean haveCompatibleNames(MemberHistory a, MemberHistory b) {
		return nicknames.compatible(a.best(MemberRecord::firstName), b.best(MemberRecord::firstName));
	}

	private static boolean haveDifferentSex(MemberHistory a, MemberHistory b) {
		String sexA = a.best(MemberRecord::sex);
		String sexB = b.best(MemberRecord::sex);
		return sexA != null && sexB != null && !sexA.equals(sexB);
	}

	// contactTimes() leaves out empty times: two people who were never called have nothing in common.
	private static boolean shareACall(MemberHistory a, MemberHistory b) {
		return !Collections.disjoint(a.contactTimes(), b.contactTimes());
	}
}
