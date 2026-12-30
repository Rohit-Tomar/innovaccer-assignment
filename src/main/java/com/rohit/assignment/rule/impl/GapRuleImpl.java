package com.rohit.assignment.rule.impl;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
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

/** Works out which gaps are still open: the newest export, minus gaps closed by a claim or by the vendor. */
@Component
@RequiredArgsConstructor
public class GapRuleImpl implements MergeRule {

	private final AppProperties properties;

	@Override
	public void apply(MergeContext context, GoldenRecord.Builder golden) {
		List<MemberVersion> rows = currentRows(context);
		Set<String> closedByVendor = closedByVendor(rows, context.measureYear());
		for (String code : reportedGaps(rows, closedByVendor)) {
			properties.measure(code).ifPresentOrElse(
					measure -> applyKnownGap(measure, closedByVendor.contains(code) || isClosedByClaim(measure, context),
							context, golden),
					() -> applyUnknownGap(code, golden));
		}
	}

	private static Set<String> reportedGaps(List<MemberVersion> rows, Set<String> closedByVendor) {
		Set<String> codes = new TreeSet<>(closedByVendor);
		rows.forEach(row -> codes.addAll(row.member().openGaps()));
		return codes;
	}

	/** Kept and flagged, but not scored until it is configured. */
	private static void applyUnknownGap(String code, GoldenRecord.Builder golden) {
		golden.unknownGap(code).dataFlag(DataFlag.UNKNOWN_GAP_CODE);
	}

	private static void applyKnownGap(MeasureDefinition measure, boolean closed, MergeContext context, GoldenRecord.Builder golden) {
		if (closed) {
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

	/** A claim proves the test was done, so it wins even over a newer row that still says "open". */
	private boolean isClosedByClaim(MeasureDefinition measure, MergeContext context) {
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
	 * A merged person has several member IDs. Take the newest row of each ID and join their gaps. Picking a single row
	 * would let one ID hide a gap that only the other reports.
	 */
	private static List<MemberVersion> currentRows(MergeContext context) {
		List<MemberVersion> newestOfEachId = context.members().stream()
				.collect(Collectors.groupingBy(version -> version.member().memberId()))
				.values().stream()
				.map(versions -> versions.stream().min(MemberHistory.NEWEST_SOURCE_FIRST).orElseThrow())
				.toList();
		return newestOfEachId.stream().filter(version -> isStillExported(version, context)).toList();
	}

	/**
	 * An ID missing from the newest v1 export no longer counts. v2 only says when a row last changed, so an older v2 row
	 * is still current, and a v1 row stays current until its member arrives in v2.
	 */
	private static boolean isStillExported(MemberVersion version, MergeContext context) {
		return version.hasOwnTimestamp() || context.members().stream()
				.filter(other -> !other.hasOwnTimestamp())
				.noneMatch(other -> other.snapshotDate().isAfter(version.snapshotDate()));
	}

	/**
	 * Gaps the vendor itself reports as done. The IDs of a merged person can disagree; then the newer row wins, and
	 * "open" wins a tie. Counts only for this measure year: next year the check is due again.
	 */
	private static Set<String> closedByVendor(List<MemberVersion> rows, int measureYear) {
		Map<String, Instant> lastOpen = newestTimeByGap(rows, MemberRecord::openGaps);
		List<MemberVersion> thisYear = rows.stream().filter(row -> row.snapshotDate().getYear() == measureYear).toList();
		return newestTimeByGap(thisYear, MemberRecord::closedGaps).entrySet().stream()
				.filter(closed -> closed.getValue().isAfter(lastOpen.getOrDefault(closed.getKey(), Instant.MIN)))
				.map(Map.Entry::getKey)
				.collect(Collectors.toSet());
	}

	private static Map<String, Instant> newestTimeByGap(List<MemberVersion> rows, Function<MemberRecord, List<String>> gaps) {
		Map<String, Instant> newest = new HashMap<>();
		for (MemberVersion row : rows) {
			gaps.apply(row.member()).forEach(code -> newest.merge(code, row.sourceTime(), (a, b) -> a.isAfter(b) ? a : b));
		}
		return newest;
	}
}
