package com.rohit.assignment.rule;

import static com.rohit.assignment.support.Members.claim;
import static com.rohit.assignment.support.Members.json;
import static com.rohit.assignment.support.Members.member;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.enums.DoNotContactReason;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.MemberRecordFactory;
import com.rohit.assignment.mapper.source.impl.ClaimV1MapperImpl;
import com.rohit.assignment.mapper.source.impl.MemberV1MapperImpl;
import com.rohit.assignment.matching.PersonGroup;
import com.rohit.assignment.model.ClaimRecord;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.model.MemberVersion;
import com.rohit.assignment.rule.impl.ConsentRuleImpl;
import com.rohit.assignment.rule.impl.DeceasedRuleImpl;
import com.rohit.assignment.rule.impl.GapRuleImpl;
import com.rohit.assignment.rule.impl.ProfileRuleImpl;
import com.rohit.assignment.support.Members;
import com.rohit.assignment.support.TestSettings;
import com.rohit.assignment.util.CanonicalJson;

import org.junit.jupiter.api.Test;

class MergeRulesTest {

	private static final String DEC_21 = "2026-12-21";

	private final AppProperties settings = TestSettings.load();
	private final MemberV1MapperImpl memberMapper = new MemberV1MapperImpl(Members.JSON, new MemberRecordFactory(settings), settings);
	private final GoldenRecordFactory factory = new GoldenRecordFactory(
			List.of(new ProfileRuleImpl(), new ConsentRuleImpl(), new DeceasedRuleImpl(), new GapRuleImpl(settings)));

	private MemberVersion row(String snapshot, Map<String, Object> member) {
		var mapped = (MappingResult.Valid<MemberRecord>) memberMapper.map(json(member));
		return new MemberVersion(mapped.value(), LocalDate.parse(snapshot), CanonicalJson.hash(json(member)));
	}

	/** Builds the record from the rows in both orders and checks that arrival order does not matter. */
	private GoldenRecord merge(List<ClaimRecord> claims, MemberVersion... rows) {
		List<MemberVersion> all = new ArrayList<>(Arrays.asList(rows));
		GoldenRecord result = build(claims, all);
		Collections.reverse(all);
		assertThat(build(claims, all)).usingRecursiveComparison().isEqualTo(result);
		return result;
	}

	private GoldenRecord build(List<ClaimRecord> claims, List<MemberVersion> rows) {
		List<MemberHistory> members = rows.stream().collect(Collectors.groupingBy(v -> v.member().memberId())).entrySet()
				.stream().map(e -> new MemberHistory(e.getKey(), e.getValue())).toList();
		return factory.build(new PersonGroup(members, List.of()), claims);
	}

	private List<ClaimRecord> claims(String code, String date, String note) {
		return List.of(((MappingResult.Valid<ClaimRecord>) new ClaimV1MapperImpl(Members.JSON).map(json(claim("A", code, date, note)))).value());
	}

	@Test
	void newestContactWinsAndBlankNeverOverwrites() {
		GoldenRecord golden = merge(List.of(),
				row(DEC_21, member("A", "phone", "(555) 555-0111", "care_manager", "Old M.", "last_contact_at", "2026-10-01T10:00:00Z")),
				row(DEC_21, member("A", "phone", "", "care_manager", "New M.", "last_contact_at", "2026-11-01T10:00:00Z",
						"last_contact_outcome", "reached")));

		assertThat(golden.careManager()).isEqualTo("New M.");
		assertThat(golden.phone()).isEqualTo("(555) 555-0111");
		assertThat(golden.lastContactOutcome()).isEqualTo("reached");
	}

	@Test
	void tiesGoToTheNewerSnapshotThenTheMoreCompleteRow() {
		assertThat(merge(List.of(), row("2026-12-14", member("A", "care_manager", "Old M.")),
				row(DEC_21, member("A", "care_manager", "New M."))).careManager()).isEqualTo("New M.");
		assertThat(merge(List.of(), row(DEC_21, member("A", "care_manager", "Full M.")),
				row(DEC_21, member("A", "care_manager", "Less M.", "phone", null))).careManager()).isEqualTo("Full M.");
	}

	@Test
	void anyOptOutWinsOverNewerData() {
		GoldenRecord golden = merge(List.of(),
				row("2026-12-14", member("A", "outreach_opt_out", "yes", "last_contact_at", "2026-09-01T10:00:00Z")),
				row(DEC_21, member("A", "outreach_opt_out", "N")));

		assertThat(golden.optedOut()).isTrue();
		assertThat(golden.doNotContactReasons()).containsExactly(DoNotContactReason.OPTED_OUT);
	}

	@Test
	void unclearOptOutAndDeathStopCallsButBlankDoesNot() {
		assertThat(merge(List.of(), row(DEC_21, member("A", "outreach_opt_out", "maybe"))).doNotContact()).isTrue();
		assertThat(merge(List.of(), row(DEC_21, member("A", "deceased_date", "2026-05-01"))).doNotContactReasons())
				.containsExactly(DoNotContactReason.DECEASED);
		assertThat(merge(List.of(), row(DEC_21, member("A", "outreach_opt_out", ""))).doNotContact()).isFalse();
	}

	@Test
	void matchingClaimClosesTheGap() {
		GoldenRecord golden = merge(claims("GSD", "2026-12-23", "closes_gap"),
				row(DEC_21, member("A", "open_gaps", List.of("GSD", "BCS-E"))));

		assertThat(golden.openGaps()).containsExactly("BCS-E");
		assertThat(golden.closedGaps()).containsExactly("GSD");
	}

	@Test
	void otherClaimsDoNotCloseIt() {
		MemberVersion member = row(DEC_21, member("A"));
		assertThat(merge(claims("A1C-LAB", "2026-11-01", "informational"), member).openGaps()).containsExactly("GSD");
		assertThat(merge(claims("GSD", "2026-11-01", "informational"), member).openGaps()).containsExactly("GSD");
		assertThat(merge(claims("GSD", "2025-12-31", "closes_gap"), member).openGaps()).containsExactly("GSD");
	}

	@Test
	void breastScreeningLooksBackToOctoberTwoYearsEarlier() {
		MemberVersion member = row(DEC_21, member("A", "open_gaps", List.of("BCS-E")));
		assertThat(merge(claims("BCS-E", "2024-10-01", "closes_gap"), member).openGaps()).isEmpty();
		assertThat(merge(claims("BCS-E", "2024-09-30", "closes_gap"), member).openGaps()).containsExactly("BCS-E");
	}

	@Test
	void mergedPersonKeepsAGapReportedByOnlyOneId() {
		GoldenRecord golden = merge(List.of(),
				row(DEC_21, member("A", "open_gaps", List.of("GSD"))),
				row(DEC_21, member("B", "open_gaps", List.of("BCS-E"))));

		assertThat(golden.openGaps()).containsExactly("BCS-E", "GSD");
		assertThat(golden.primaryMemberId()).isEqualTo("A");
	}

	@Test
	void gapsComeFromTheNewestSnapshotOnly() {
		assertThat(merge(List.of(),
				row("2026-12-14", member("A", "open_gaps", List.of("GSD", "BCS-E"), "last_contact_at", "2026-12-10T10:00:00Z")),
				row(DEC_21, member("A", "open_gaps", List.of("GSD"), "last_contact_at", "2026-12-01T10:00:00Z")))
				.openGaps()).containsExactly("GSD");
	}

	@Test
	void unusualDataIsKeptAndFlagged() {
		GoldenRecord golden = merge(List.of(), row(DEC_21, member("A", "sex", "M", "open_gaps", List.of("BCS-E", "NEW-1"),
				"risk_score", null, "last_contact_at", "2026-12-29T06:00:00Z")));

		assertThat(golden.unknownGaps()).containsExactly("NEW-1");
		assertThat(golden.openGaps()).containsExactly("BCS-E");
		assertThat(golden.dataFlags()).containsExactlyInAnyOrder(DataFlag.UNKNOWN_GAP_CODE,
				DataFlag.UNEXPECTED_SEX_FOR_MEASURE, DataFlag.MISSING_RISK_SCORE, DataFlag.CONTACT_AFTER_SNAPSHOT);
	}
}
