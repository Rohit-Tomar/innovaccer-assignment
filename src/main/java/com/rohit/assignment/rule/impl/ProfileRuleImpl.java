package com.rohit.assignment.rule.impl;

import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.util.List;

import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.model.MemberVersion;
import com.rohit.assignment.model.MergeContext;
import com.rohit.assignment.rule.MergeRule;

import org.springframework.stereotype.Component;

/** Contact details, risk score and last contact: the newest contact wins and blanks never overwrite. */
@Component
public class ProfileRuleImpl implements MergeRule {

	@Override
	public void apply(MergeContext context, GoldenRecord.Builder golden) {
		List<MemberVersion> rows = context.members();
		BigDecimal riskScore = MemberHistory.best(rows, MemberRecord::riskScore);
		golden.name(MemberHistory.best(rows, MemberRecord::firstName), MemberHistory.best(rows, MemberRecord::lastName))
				.demographics(MemberHistory.best(rows, MemberRecord::sex), MemberHistory.best(rows, MemberRecord::birthYear),
						MemberHistory.best(rows, MemberRecord::preferredLanguage), MemberHistory.best(rows, MemberRecord::phone))
				.care(MemberHistory.best(rows, MemberRecord::careManager), riskScore);

		// Time and outcome come from the same row; mixing rows would invent a call that never happened.
		MemberRecord newest = rows.stream().min(MemberHistory.NEWEST_CONTACT_FIRST).orElseThrow().member();
		golden.lastContact(newest.lastContactAt(), newest.lastContactOutcome());

		if (riskScore == null) {
			golden.flag(DataFlag.MISSING_RISK_SCORE);
		}
		if (newest.lastContactAt() != null
				&& newest.lastContactAt().atZone(ZoneOffset.UTC).toLocalDate().isAfter(context.snapshotDate())) {
			golden.flag(DataFlag.CONTACT_AFTER_SNAPSHOT);
		}
		if (context.possibleDuplicate()) {
			golden.flag(DataFlag.POSSIBLE_DUPLICATE);
		}
		MemberVersion latest = rows.stream().min(MemberHistory.NEWEST_SNAPSHOT_FIRST).orElseThrow();
		latest.member().flags().forEach(golden::flag);
	}
}
