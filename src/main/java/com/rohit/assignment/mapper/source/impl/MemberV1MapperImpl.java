package com.rohit.assignment.mapper.source.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.enums.OptOutStatus;
import com.rohit.assignment.enums.RejectReason;
import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.RecordMapper;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.util.RowReader;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;

/**
 * Reads the v1 member export. A row is rejected only when we cannot tell who it is or which gaps are open;
 * any other bad value is flagged, because dropping the row could also drop an opt-out.
 */
@Component
public class MemberV1MapperImpl implements RecordMapper<MemberRecord> {

	private static final BigDecimal MAX_RISK = BigDecimal.valueOf(1000);

	private final Set<String> optedOutValues;
	private final Set<String> optedInValues;

	public MemberV1MapperImpl(AppProperties properties) {
		this.optedOutValues = upperCase(properties.optOut().optedOutValues());
		this.optedInValues = upperCase(properties.optOut().optedInValues());
	}

	@Override
	public SourceType source() {
		return SourceType.MEMBERS;
	}

	@Override
	public String version() {
		return "v1";
	}

	@Override
	public MappingResult<MemberRecord> map(JsonNode row) {
		if (!row.isObject()) {
			return new MappingResult.Rejected<>(RejectReason.NOT_AN_OBJECT, null);
		}
		String memberId = RowReader.text(row, "member_id");
		if (memberId == null) {
			return new MappingResult.Rejected<>(RejectReason.MISSING_FIELD, "member_id");
		}
		if (!RowReader.isValidMemberId(memberId)) {
			return new MappingResult.Rejected<>(RejectReason.INVALID_FIELD, "member_id");
		}
		List<String> openGaps = openGaps(row.get("open_gaps"));
		if (openGaps == null) {
			return new MappingResult.Rejected<>(RejectReason.INVALID_FIELD, "open_gaps");
		}

		Set<DataFlag> flags = EnumSet.noneOf(DataFlag.class);
		Integer birthYear = birthYear(row, flags);
		BigDecimal riskScore = riskScore(row, flags);
		Instant lastContactAt = RowReader.instant(RowReader.text(row, "last_contact_at"));
		if (lastContactAt == null && RowReader.isPresent(row, "last_contact_at")) {
			flags.add(DataFlag.INVALID_CONTACT_TIME);
		}
		// An unreadable date of death still means someone reported a death, so the member is not called.
		boolean deceased = RowReader.isPresent(row, "deceased_date");
		LocalDate deceasedDate = RowReader.date(RowReader.text(row, "deceased_date"));
		if (deceased && deceasedDate == null) {
			flags.add(DataFlag.INVALID_DECEASED_DATE);
		}

		return new MappingResult.Valid<>(memberId, new MemberRecord(
				memberId,
				RowReader.text(row, "first_name"),
				RowReader.text(row, "last_name"),
				upper(RowReader.text(row, "sex")),
				birthYear,
				lower(RowReader.text(row, "preferred_language")),
				RowReader.text(row, "phone"),
				RowReader.text(row, "care_manager"),
				riskScore,
				openGaps,
				lastContactAt,
				RowReader.text(row, "last_contact_outcome"),
				optOut(row),
				deceased,
				deceasedDate,
				Set.copyOf(flags)));
	}

	private OptOutStatus optOut(JsonNode row) {
		if (!RowReader.isPresent(row, "outreach_opt_out")) {
			return OptOutStatus.BLANK;
		}
		String value = upper(RowReader.text(row, "outreach_opt_out"));
		if (value != null && optedOutValues.contains(value)) {
			return OptOutStatus.OPTED_OUT;
		}
		return value != null && optedInValues.contains(value) ? OptOutStatus.OPTED_IN : OptOutStatus.UNRECOGNISED;
	}

	private static List<String> openGaps(JsonNode node) {
		if (node == null || !node.isArray()) {
			return null;
		}
		List<String> gaps = new ArrayList<>();
		for (JsonNode item : node) {
			if (!item.isString() || item.asString().isBlank()) {
				return null;
			}
			gaps.add(item.asString().replaceAll("\\p{Cntrl}", "").strip().toUpperCase(Locale.ROOT));
		}
		return gaps.stream().distinct().sorted().toList();
	}

	private static Integer birthYear(JsonNode row, Set<DataFlag> flags) {
		String text = RowReader.text(row, "birth_year");
		if (text != null && text.matches("(19|20)\\d{2}")) {
			return Integer.valueOf(text);
		}
		if (RowReader.isPresent(row, "birth_year")) {
			flags.add(DataFlag.INVALID_BIRTH_YEAR);
		}
		return null;
	}

	private static BigDecimal riskScore(JsonNode row, Set<DataFlag> flags) {
		if (!RowReader.isPresent(row, "risk_score")) {
			return null;
		}
		String text = RowReader.text(row, "risk_score");
		if (text != null && text.matches("\\d{1,4}(\\.\\d{1,10})?")) {
			BigDecimal score = new BigDecimal(text);
			if (score.compareTo(MAX_RISK) <= 0) {
				return score;
			}
		}
		flags.add(DataFlag.INVALID_RISK_SCORE);
		return null;
	}

	private static Set<String> upperCase(Set<String> values) {
		return values.stream().map(MemberV1MapperImpl::upper).collect(Collectors.toUnmodifiableSet());
	}

	private static String upper(String text) {
		return text == null ? null : text.toUpperCase(Locale.ROOT);
	}

	private static String lower(String text) {
		return text == null ? null : text.toLowerCase(Locale.ROOT);
	}
}
