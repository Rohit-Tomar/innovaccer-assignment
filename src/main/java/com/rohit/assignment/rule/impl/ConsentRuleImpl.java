package com.rohit.assignment.rule.impl;

import java.util.Set;
import java.util.stream.Collectors;

import com.rohit.assignment.enums.DoNotContactReason;
import com.rohit.assignment.enums.OptOutStatus;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MergeContext;
import com.rohit.assignment.rule.MergeRule;

import org.springframework.stereotype.Component;

/** Any opt-out, from any source at any time, wins over newer data. The member stays, flagged. */
@Component
public class ConsentRuleImpl implements MergeRule {

	@Override
	public void apply(MergeContext context, GoldenRecord.Builder golden) {
		Set<OptOutStatus> seen = context.members().stream().map(v -> v.member().optOut()).collect(Collectors.toSet());
		golden.optedOut(seen.contains(OptOutStatus.OPTED_OUT));
		if (seen.contains(OptOutStatus.OPTED_OUT)) {
			golden.doNotContactReason(DoNotContactReason.OPTED_OUT);
		}
		if (seen.contains(OptOutStatus.UNRECOGNISED)) {
			golden.doNotContactReason(DoNotContactReason.UNRECOGNISED_OPT_OUT);
		}
		// If this may be the same person as someone we must not call, wait for a human review.
		if (context.possibleDuplicateBlocked()) {
			golden.doNotContactReason(DoNotContactReason.POSSIBLE_DUPLICATE_BLOCKED);
		}
	}
}
