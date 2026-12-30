package com.rohit.assignment.rule;

import com.rohit.assignment.model.DoNotContactReason;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.model.MergeContext;

import org.springframework.stereotype.Component;

/** One report of a death is enough to stop all calls. */
@Component
public class DeceasedRule implements MergeRule {

	@Override
	public void apply(MergeContext context, GoldenRecord.Builder golden) {
		boolean deceased = context.members().stream().anyMatch(version -> version.member().deceased());
		golden.deceased(deceased, MemberHistory.best(context.members(), MemberRecord::deceasedDate));
		if (deceased) {
			golden.block(DoNotContactReason.DECEASED);
		}
	}
}
