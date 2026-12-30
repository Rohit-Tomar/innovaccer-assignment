package com.rohit.assignment.mapper;

import static com.rohit.assignment.support.Members.json;
import static com.rohit.assignment.support.Members.member;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.enums.OptOutStatus;
import com.rohit.assignment.mapper.source.MapperRegistry;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.MemberRecordFactory;
import com.rohit.assignment.mapper.source.impl.ClaimV1MapperImpl;
import com.rohit.assignment.mapper.source.impl.MemberV1MapperImpl;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.support.Members;
import com.rohit.assignment.support.TestSettings;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class MemberV1MapperTest {

	private final MemberV1MapperImpl mapper = new MemberV1MapperImpl(Members.JSON, new MemberRecordFactory(TestSettings.load()), TestSettings.load());

	private MemberRecord map(Object... changes) {
		return ((MappingResult.Valid<MemberRecord>) mapper.map(json(member("T-1", changes)))).value();
	}

	private String rejectedField(Object... changes) {
		return ((MappingResult.Rejected<MemberRecord>) mapper.map(json(member("T-1", changes)))).field();
	}

	@ParameterizedTest
	@CsvSource({ "Y,OPTED_OUT", "yes,OPTED_OUT", "TRUE,OPTED_OUT", "1,OPTED_OUT", "N,OPTED_IN", "no,OPTED_IN", "0,OPTED_IN",
			"'',BLANK", "'  ',BLANK", "maybe,UNRECOGNISED" })
	void readsEveryOptOutSpelling(String value, OptOutStatus expected) {
		assertThat(map("outreach_opt_out", value).optOut()).isEqualTo(expected);
	}

	@Test
	void readsOptOutSentAsBooleanOrNumber() {
		assertThat(map("outreach_opt_out", true).optOut()).isEqualTo(OptOutStatus.OPTED_OUT);
		assertThat(map("outreach_opt_out", 1).optOut()).isEqualTo(OptOutStatus.OPTED_OUT);
		assertThat(map("outreach_opt_out", List.of("Y")).optOut()).isEqualTo(OptOutStatus.UNRECOGNISED);
	}

	@ParameterizedTest
	@ValueSource(strings = { "2026-11-13T23:23:00Z", "2026-11-13T18:23:00-05:00", "2026-11-13T17:23:00-06:00", "2026-11-13T23:23:00" })
	void convertsEveryTimeToUtc(String time) {
		assertThat(map("last_contact_at", time).lastContactAt()).isEqualTo(Instant.parse("2026-11-13T23:23:00Z"));
	}

	@Test
	void flagsBadValuesInsteadOfLosingTheRow() {
		MemberRecord record = map("risk_score", "high", "birth_year", 12, "last_contact_at", "soon", "deceased_date", "unknown");

		assertThat(record.riskScore()).isNull();
		assertThat(record.deceased()).isTrue();
		assertThat(record.flags()).containsExactlyInAnyOrder(DataFlag.INVALID_RISK_SCORE, DataFlag.INVALID_BIRTH_YEAR,
				DataFlag.INVALID_CONTACT_TIME, DataFlag.INVALID_DECEASED_DATE);
		assertThat(map("risk_score", -1).flags()).containsExactly(DataFlag.INVALID_RISK_SCORE);
	}

	@Test
	void rejectsRowsWithoutAUsableIdOrGapList() {
		assertThat(rejectedField("member_id", " ")).isEqualTo("member_id");
		assertThat(rejectedField("member_id", "a b/c")).isEqualTo("member_id");
		assertThat(rejectedField("open_gaps", null)).isEqualTo("open_gaps");
		assertThat(rejectedField("open_gaps", Arrays.asList("GSD", null))).isEqualTo("open_gaps");
		assertThat(mapper.map(json("text"))).isInstanceOf(MappingResult.Rejected.class);
		assertThat(mapper.map(json(null))).isInstanceOf(MappingResult.Rejected.class);
	}

	@Test
	void neverPrintsMemberValues() {
		assertThat(map().toString()).doesNotContain("Testa", "555", "T-1");
	}

	@Test
	void twoMappersForOneVersionStopStartup() {
		assertThatIllegalStateException().isThrownBy(
				() -> new MapperRegistry(List.of(new ClaimV1MapperImpl(Members.JSON), new ClaimV1MapperImpl(Members.JSON))));
	}
}
