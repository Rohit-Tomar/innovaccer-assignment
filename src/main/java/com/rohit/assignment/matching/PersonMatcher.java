package com.rohit.assignment.matching;

import java.util.Collections;

import com.rohit.assignment.enums.MatchDecision;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberRecord;

import org.springframework.stereotype.Component;

/** Compares two member IDs that already share a person key (last name, birth year, phone). */
@Component
public class PersonMatcher {

	private final NicknameDictionary nicknames;

	public PersonMatcher(NicknameDictionary nicknames) {
		this.nicknames = nicknames;
	}

	public MatchDecision match(MemberHistory a, MemberHistory b) {
		if (!nicknames.compatible(a.best(MemberRecord::firstName), b.best(MemberRecord::firstName))) {
			return MatchDecision.DIFFERENT; // for example, family members sharing a phone
		}
		String sexA = a.best(MemberRecord::sex);
		String sexB = b.best(MemberRecord::sex);
		if (sexA != null && sexB != null && !sexA.equals(sexB)) {
			return MatchDecision.REVIEW;
		}
		// A similar name is not enough to mix two people's health data. We also need the same logged call.
		// contactTimes() leaves out empty times: two people who were never called have nothing in common.
		boolean shareACall = !Collections.disjoint(a.contactTimes(), b.contactTimes());
		return shareACall ? MatchDecision.SAME : MatchDecision.REVIEW;
	}
}
