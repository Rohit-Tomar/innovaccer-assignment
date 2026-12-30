package com.rohit.assignment.mapper;

import static com.rohit.assignment.support.Members.gap;
import static com.rohit.assignment.support.Members.json;
import static com.rohit.assignment.support.Members.memberV2;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.enums.OptOutStatus;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.MemberRecordFactory;
import com.rohit.assignment.mapper.source.impl.MemberV2MapperImpl;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.support.TestSettings;

import org.junit.jupiter.api.Test;

class MemberV2MapperTest {

	private static final String UPDATED = "2026-12-26T09:00:00Z";

	private final AppProperties settings = TestSettings.load();
	private final MemberV2MapperImpl mapper = new MemberV2MapperImpl(new MemberRecordFactory(settings), settings);

	private MappingResult.Valid<MemberRecord> valid(Object... changes) {
		return (MappingResult.Valid<MemberRecord>) mapper.map(json(memberV2("T-1", UPDATED, changes)));
	}

	private String rejectedField(Object... changes) {
		return ((MappingResult.Rejected<MemberRecord>) mapper.map(json(memberV2("T-1", UPDATED, changes)))).field();
	}

	private OptOutStatus consent(Object value) {
		return valid("consent", value).value().optOut();
	}

	@Test
	void readsEveryRenamedField() {
		var row = valid("gaps", List.of(gap("GSD", "open"), gap("BCS-E", "closed")), "deceased_on", "2026-12-18");

		assertThat(row.asOf()).isEqualTo(LocalDate.of(2026, 12, 26));
		assertThat(row.value()).isEqualTo(MemberRecord.builder().memberId("T-1").firstName("Testa").lastName("SampleT1").sex("F")
				.birthYear(1960).preferredLanguage("en").phone("+15555550100").careManager("Manager A.")
				.riskScore(new BigDecimal("2.0")).openGaps(List.of("GSD")).closedGaps(List.of("BCS-E"))
				.lastContactAt(Instant.parse("2026-12-01T10:00:00Z")).lastContactOutcome("voicemail").optOut(OptOutStatus.OPTED_IN)
				.deceased(true).deceasedDate(LocalDate.of(2026, 12, 18)).sourceUpdatedAt(Instant.parse(UPDATED))
				.flags(java.util.Set.of()).build());
	}

	@Test
	void onlyAClearYesAllowsCalls() {
		assertThat(consent(Map.of("outreach", "granted"))).isEqualTo(OptOutStatus.OPTED_IN);
		assertThat(consent(Map.of("outreach", "Withdrawn"))).isEqualTo(OptOutStatus.OPTED_OUT);
		assertThat(consent(Map.of("outreach", "maybe"))).isEqualTo(OptOutStatus.UNRECOGNISED);
		assertThat(consent(Map.of("outreach", " "))).isEqualTo(OptOutStatus.UNRECOGNISED);
		assertThat(consent(null)).isEqualTo(OptOutStatus.UNRECOGNISED);
		assertThat(consent("granted")).as("not where the changelog puts it").isEqualTo(OptOutStatus.UNRECOGNISED);
	}

	@Test
	void aMemberNeverContactedIsValid() {
		assertThat(valid("last_contact", null).value().lastContactAt()).isNull();
		assertThat(valid("last_contact", null).value().flags()).isEmpty();
	}

	@Test
	void badValuesAreFlaggedButTheRowIsKept() {
		assertThat(valid("risk", Map.of("score", "high"), "deceased_on", "unknown").value().flags())
				.containsExactlyInAnyOrder(DataFlag.INVALID_RISK_SCORE, DataFlag.INVALID_DECEASED_DATE);
	}

	@Test
	void rowsWeCannotTrustAreSetAside() {
		assertThat(rejectedField("member_ref", null)).isEqualTo("member_ref");
		assertThat(rejectedField("member_ref", "a b/c")).isEqualTo("member_ref");
		assertThat(rejectedField("gaps", null)).isEqualTo("gaps");
		assertThat(rejectedField("gaps", List.of("GSD"))).isEqualTo("gaps");
		assertThat(rejectedField("gaps", List.of(gap("GSD", "pending")))).isEqualTo("gaps");
		assertThat(rejectedField("meta", null)).isEqualTo("meta.source_updated_at");
		assertThat(mapper.map(json("text"))).isInstanceOf(MappingResult.Rejected.class);
	}
}
