package com.rohit.assignment.rule.impl;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.config.MeasureDefinition;
import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.model.ClaimRecord;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.model.MemberVersion;
import com.rohit.assignment.model.MergeContext;
import com.rohit.assignment.rule.MergeRule;

import org.springframework.stereotype.Component;

/** Works out which gaps are still open: the newest export, minus gaps closed by a claim. */
@Component
public class GapRuleImpl implements MergeRule {

	private final AppProperties properties;
	private final Set<String> closingNotes;

	public GapRuleImpl(AppProperties properties) {
		this.properties = properties;
		this.closingNotes = properties.claims().closingNotes().stream()
				.map(note -> note.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
	}

	@Override
	public void apply(MergeContext context, GoldenRecord.Builder golden) {
		Set<String> open = new TreeSet<>();
		Set<String> closed = new TreeSet<>();
		Set<String> unknown = new TreeSet<>();
		String sex = MemberHistory.best(context.members(), MemberRecord::sex);

		for (String code : reportedGaps(context)) {
			MeasureDefinition measure = properties.measure(code).orElse(null);
			if (measure == null) {
				unknown.add(code); // kept and flagged, but not scored until it is configured
				golden.flag(DataFlag.UNKNOWN_GAP_CODE);
				continue;
			}
			boolean isClosed = context.claims().stream().anyMatch(claim -> closes(claim, measure, context.measureYear()));
			(isClosed ? closed : open).add(code);
			if (measure.expectedSex() != null && sex != null && !measure.expectedSex().equals(sex)) {
				golden.flag(DataFlag.UNEXPECTED_SEX_FOR_MEASURE);
			}
		}
		golden.gaps(open, closed, unknown);
	}

	/**
	 * A merged person has several member IDs. Take the newest row of each ID, keep only the IDs in the newest
	 * export, and join their gaps. Picking a single row would let one ID hide a gap that only the other reports.
	 */
	private static Set<String> reportedGaps(MergeContext context) {
		return context.members().stream()
				.collect(Collectors.groupingBy(version -> version.member().memberId()))
				.values().stream()
				.map(GapRuleImpl::newest)
				.filter(version -> version.snapshotDate().equals(context.snapshotDate()))
				.flatMap(version -> version.member().openGaps().stream())
				.collect(Collectors.toCollection(TreeSet::new));
	}

	private static MemberVersion newest(List<MemberVersion> versions) {
		return versions.stream().min(MemberHistory.NEWEST_SNAPSHOT_FIRST).orElseThrow();
	}

	private boolean closes(ClaimRecord claim, MeasureDefinition measure, int measureYear) {
		return measure.code().equals(claim.code())
				&& claim.note() != null && closingNotes.contains(claim.note().toLowerCase(Locale.ROOT))
				&& measure.covers(claim.serviceDate(), measureYear);
	}
}
