package com.rohit.assignment.rule.impl;

import java.util.List;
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
import com.rohit.assignment.util.TextUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** Works out which gaps are still open: the newest export, minus gaps closed by a claim. */
@Component
@RequiredArgsConstructor
public class GapRuleImpl implements MergeRule {

	private final AppProperties properties;

	@Override
	public void apply(MergeContext context, GoldenRecord.Builder golden) {
		for (String code : reportedGaps(context)) {
			properties.measure(code).ifPresentOrElse(
					measure -> applyKnownGap(measure, context, golden),
					() -> applyUnknownGap(code, golden));
		}
	}

	/** Kept and flagged, but not scored until it is configured. */
	private static void applyUnknownGap(String code, GoldenRecord.Builder golden) {
		golden.unknownGap(code).dataFlag(DataFlag.UNKNOWN_GAP_CODE);
	}

	private void applyKnownGap(MeasureDefinition measure, MergeContext context, GoldenRecord.Builder golden) {
		if (isClosed(measure, context)) {
			golden.closedGap(measure.code());
		}
		else {
			golden.openGap(measure.code());
		}
		if (isUnexpectedSex(measure, context.best(MemberRecord::sex))) {
			golden.dataFlag(DataFlag.UNEXPECTED_SEX_FOR_MEASURE);
		}
	}

	private static boolean isUnexpectedSex(MeasureDefinition measure, String sex) {
		return measure.expectedSex() != null && sex != null && !measure.expectedSex().equals(sex);
	}

	private boolean isClosed(MeasureDefinition measure, MergeContext context) {
		return context.claims().stream().anyMatch(claim -> closes(claim, measure, context.measureYear()));
	}

	private boolean closes(ClaimRecord claim, MeasureDefinition measure, int measureYear) {
		return measure.code().equals(claim.code())
				&& hasClosingNote(claim)
				&& measure.covers(claim.serviceDate(), measureYear);
	}

	private boolean hasClosingNote(ClaimRecord claim) {
		if (claim.note() == null) {
			return false;
		}
		return properties.claims().closingNotes().stream().map(TextUtils::lower).anyMatch(TextUtils.lower(claim.note())::equals);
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
}
