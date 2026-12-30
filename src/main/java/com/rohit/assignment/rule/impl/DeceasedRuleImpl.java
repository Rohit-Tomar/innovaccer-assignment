package com.rohit.assignment.rule.impl;

import com.rohit.assignment.enums.DoNotContactReason;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.model.MergeContext;
import com.rohit.assignment.rule.MergeRule;

import org.springframework.stereotype.Component;

/** One report of a death is enough to stop all calls. */
@Component
public class DeceasedRuleImpl implements MergeRule {

	@Override
	public void apply(MergeContext context, GoldenRecord.Builder golden) {
		boolean deceased = context.members().stream().anyMatch(version -> version.member().deceased());
		golden.deceased(deceased, MemberHistory.best(context.members(), MemberRecord::deceasedDate));
		if (deceased) {
			golden.block(DoNotContactReason.DECEASED);
		}
	}
}
