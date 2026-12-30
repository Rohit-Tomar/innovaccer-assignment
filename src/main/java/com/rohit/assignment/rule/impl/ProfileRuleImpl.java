package com.rohit.assignment.rule.impl;

import java.time.LocalDate;
import java.time.ZoneOffset;

import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.model.MergeContext;
import com.rohit.assignment.rule.MergeRule;

import org.springframework.stereotype.Component;

/** Contact details, risk score and last contact: the newest contact wins and blanks never overwrite. */
@Component
public class ProfileRuleImpl implements MergeRule {

	@Override
	public void apply(MergeContext context, GoldenRecord.Builder golden) {
		applyProfile(context, golden);
		applyLastContact(context, golden);
		applyFlags(context, golden);
	}

	private static void applyProfile(MergeContext context, GoldenRecord.Builder golden) {
		golden.firstName(context.best(MemberRecord::firstName))
				.lastName(context.best(MemberRecord::lastName))
				.sex(context.best(MemberRecord::sex))
				.birthYear(context.best(MemberRecord::birthYear))
				.preferredLanguage(context.best(MemberRecord::preferredLanguage))
				.phone(context.best(MemberRecord::phone))
				.careManager(context.best(MemberRecord::careManager))
				.riskScore(context.best(MemberRecord::riskScore));
	}

	/** Time and outcome come from the same row; mixing rows would invent a call that never happened. */
	private static void applyLastContact(MergeContext context, GoldenRecord.Builder golden) {
		MemberRecord newest = context.newest(MemberHistory.NEWEST_CONTACT_FIRST);
		golden.lastContactAt(newest.lastContactAt()).lastContactOutcome(newest.lastContactOutcome());
	}

	private static void applyFlags(MergeContext context, GoldenRecord.Builder golden) {
		golden.dataFlags(context.newest(MemberHistory.NEWEST_SNAPSHOT_FIRST).flags());
		if (context.best(MemberRecord::riskScore) == null) {
			golden.dataFlag(DataFlag.MISSING_RISK_SCORE);
		}
		if (isContactedAfterSnapshot(context)) {
			golden.dataFlag(DataFlag.CONTACT_AFTER_SNAPSHOT);
		}
		if (context.possibleDuplicate()) {
			golden.dataFlag(DataFlag.POSSIBLE_DUPLICATE);
		}
	}

	private static boolean isContactedAfterSnapshot(MergeContext context) {
		MemberRecord newest = context.newest(MemberHistory.NEWEST_CONTACT_FIRST);
		if (newest.lastContactAt() == null) {
			return false;
		}
		LocalDate contactDate = newest.lastContactAt().atZone(ZoneOffset.UTC).toLocalDate();
		return contactDate.isAfter(context.snapshotDate());
	}
}
