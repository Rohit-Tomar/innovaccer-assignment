package com.rohit.assignment.mapper.source.impl;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.enums.OptOutStatus;
import com.rohit.assignment.enums.RejectReason;
import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.MappingResult.Rejected;
import com.rohit.assignment.mapper.source.MappingResult.Valid;
import com.rohit.assignment.mapper.source.MemberV1Row;
import com.rohit.assignment.mapper.source.RecordMapper;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.util.RowReader;
import com.rohit.assignment.util.TextUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the v1 member export. A row is rejected only when we cannot tell who it is or which gaps are open;
 * any other bad value is flagged, because dropping the row could also drop an opt-out.
 */
@Component
@RequiredArgsConstructor
public class MemberV1MapperImpl implements RecordMapper<MemberRecord> {

	private static final String YEAR_FORMAT = "\\d{4}";
	private static final String RISK_SCORE_FORMAT = "\\d{1,4}(\\.\\d{1,10})?";

	private final JsonMapper json;
	private final AppProperties properties;

	@Override
	public SourceType source() {
		return SourceType.MEMBERS;
	}

	@Override
	public String version() {
		return "v1";
	}

	@Override
	public MappingResult<MemberRecord> map(JsonNode raw) {
		if (!raw.isObject()) {
			return new Rejected<>(RejectReason.NOT_AN_OBJECT, null);
		}
		MemberV1Row row = json.treeToValue(raw, MemberV1Row.class);
		Optional<Rejected<MemberRecord>> problem = validate(row);
		if (problem.isPresent()) {
			return problem.get();
		}
		MemberRecord member = toMember(row);
		return new Valid<>(member.memberId(), member);
	}

	private static Optional<Rejected<MemberRecord>> validate(MemberV1Row row) {
		Optional<String> memberId = RowReader.text(row.memberId());
		if (memberId.isEmpty()) {
			return reject(RejectReason.MISSING_FIELD, "member_id");
		}
		if (!RowReader.isValidMemberId(memberId.get())) {
			return reject(RejectReason.INVALID_FIELD, "member_id");
		}
		if (!isListOfCodes(row.openGaps())) {
			return reject(RejectReason.INVALID_FIELD, "open_gaps");
		}
		return Optional.empty();
	}

	private static Optional<Rejected<MemberRecord>> reject(RejectReason reason, String field) {
		return Optional.of(new Rejected<>(reason, field));
	}

	private static boolean isListOfCodes(JsonNode field) {
		return field != null && field.isArray()
				&& field.valueStream().allMatch(item -> item.isString() && !item.asString().isBlank());
	}

	/** Only for a valid row, so the member ID and the gap list are there. */
	private MemberRecord toMember(MemberV1Row row) {
		return MemberRecord.builder()
				.memberId(RowReader.text(row.memberId()).orElseThrow())
				.firstName(RowReader.text(row.firstName()).orElse(null))
				.lastName(RowReader.text(row.lastName()).orElse(null))
				.sex(RowReader.text(row.sex()).map(TextUtils::upper).orElse(null))
				.birthYear(birthYear(row).orElse(null))
				.preferredLanguage(RowReader.text(row.preferredLanguage()).map(TextUtils::lower).orElse(null))
				.phone(RowReader.text(row.phone()).orElse(null))
				.careManager(RowReader.text(row.careManager()).orElse(null))
				.riskScore(riskScore(row).orElse(null))
				.openGaps(openGaps(row))
				.lastContactAt(RowReader.instant(row.lastContactAt()).orElse(null))
				.lastContactOutcome(RowReader.text(row.lastContactOutcome()).orElse(null))
				.optOut(optOut(row))
				.deceased(isDeceased(row))
				.deceasedDate(RowReader.date(row.deceasedDate()).orElse(null))
				.flags(flags(row))
				.build();
	}

	private static List<String> openGaps(MemberV1Row row) {
		return row.openGaps().valueStream()
				.map(item -> TextUtils.upper(TextUtils.removeControlCharacters(item.asString())))
				.distinct().sorted().toList();
	}

	private Optional<Integer> birthYear(MemberV1Row row) {
		return RowReader.text(row.birthYear())
				.filter(text -> text.matches(YEAR_FORMAT))
				.map(Integer::valueOf)
				.filter(year -> year >= properties.member().minBirthYear() && year <= properties.member().maxBirthYear());
	}

	private Optional<BigDecimal> riskScore(MemberV1Row row) {
		return RowReader.text(row.riskScore())
				.filter(text -> text.matches(RISK_SCORE_FORMAT))
				.map(BigDecimal::new)
				.filter(score -> score.compareTo(properties.member().maxRiskScore()) <= 0);
	}

	private OptOutStatus optOut(MemberV1Row row) {
		if (!RowReader.isPresent(row.outreachOptOut())) {
			return OptOutStatus.BLANK;
		}
		return RowReader.text(row.outreachOptOut()).map(this::readOptOut).orElse(OptOutStatus.UNRECOGNISED);
	}

	private OptOutStatus readOptOut(String answer) {
		if (isOneOf(properties.optOut().optedOutValues(), answer)) {
			return OptOutStatus.OPTED_OUT;
		}
		return isOneOf(properties.optOut().optedInValues(), answer) ? OptOutStatus.OPTED_IN : OptOutStatus.UNRECOGNISED;
	}

	private static boolean isOneOf(Set<String> values, String answer) {
		return values.stream().map(TextUtils::upper).anyMatch(TextUtils.upper(answer)::equals);
	}

	// An unreadable date of death still means someone reported a death, so the member is not called.
	private static boolean isDeceased(MemberV1Row row) {
		return RowReader.isPresent(row.deceasedDate());
	}

	private Set<DataFlag> flags(MemberV1Row row) {
		return Stream.of(
				flagIfUnreadable(row.birthYear(), birthYear(row), DataFlag.INVALID_BIRTH_YEAR),
				flagIfUnreadable(row.riskScore(), riskScore(row), DataFlag.INVALID_RISK_SCORE),
				flagIfUnreadable(row.lastContactAt(), RowReader.instant(row.lastContactAt()), DataFlag.INVALID_CONTACT_TIME),
				flagIfUnreadable(row.deceasedDate(), RowReader.date(row.deceasedDate()), DataFlag.INVALID_DECEASED_DATE))
				.flatMap(Optional::stream)
				.collect(Collectors.toUnmodifiableSet());
	}

	/** The source sent something, but we could not read a value from it. */
	private static Optional<DataFlag> flagIfUnreadable(JsonNode field, Optional<?> value, DataFlag flag) {
		return RowReader.isPresent(field) && value.isEmpty() ? Optional.of(flag) : Optional.empty();
	}
}
