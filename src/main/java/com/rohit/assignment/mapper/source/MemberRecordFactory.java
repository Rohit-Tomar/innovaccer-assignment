package com.rohit.assignment.mapper.source;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.util.RowReader;
import com.rohit.assignment.util.TextUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;

/** Cleans the fields of a member row, whichever export version they came from. A bad value is flagged, not used. */
@Component
@RequiredArgsConstructor
public class MemberRecordFactory {

	private static final String YEAR_FORMAT = "\\d{4}";
	private static final String RISK_SCORE_FORMAT = "\\d{1,4}(\\.\\d{1,10})?";

	private final AppProperties properties;

	public MemberRecord create(MemberFields fields) {
		return MemberRecord.builder()
				.memberId(fields.memberId())
				.firstName(RowReader.text(fields.firstName()).orElse(null))
				.lastName(RowReader.text(fields.lastName()).orElse(null))
				.sex(RowReader.text(fields.sex()).map(TextUtils::upper).orElse(null))
				.birthYear(birthYear(fields).orElse(null))
				.preferredLanguage(RowReader.text(fields.preferredLanguage()).map(TextUtils::lower).orElse(null))
				.phone(RowReader.text(fields.phone()).orElse(null))
				.careManager(RowReader.text(fields.careManager()).orElse(null))
				.riskScore(riskScore(fields).orElse(null))
				.openGaps(cleanCodes(fields.openGaps()))
				.closedGaps(cleanCodes(fields.closedGaps()))
				.lastContactAt(RowReader.instant(fields.lastContactAt()).orElse(null))
				.lastContactOutcome(RowReader.text(fields.lastContactOutcome()).map(this::usualOutcome).orElse(null))
				.optOut(fields.optOut())
				.deceased(isDeceased(fields))
				.deceasedDate(RowReader.date(fields.deceasedDate()).orElse(null))
				.sourceUpdatedAt(fields.sourceUpdatedAt())
				.flags(flags(fields))
				.build();
	}

	private static List<String> cleanCodes(List<String> codes) {
		return codes.stream()
				.map(code -> TextUtils.upper(TextUtils.removeControlCharacters(code)))
				.distinct().sorted().toList();
	}

	private Optional<Integer> birthYear(MemberFields fields) {
		return RowReader.text(fields.birthYear())
				.filter(text -> text.matches(YEAR_FORMAT))
				.map(Integer::valueOf)
				.filter(year -> year >= properties.member().minBirthYear() && year <= properties.member().maxBirthYear());
	}

	private Optional<BigDecimal> riskScore(MemberFields fields) {
		return RowReader.text(fields.riskScore())
				.filter(text -> text.matches(RISK_SCORE_FORMAT))
				.map(BigDecimal::new)
				.filter(score -> score.compareTo(properties.member().maxRiskScore()) <= 0);
	}

	/** v2 renamed some outcomes. API users keep seeing the words they already know. */
	private String usualOutcome(String outcome) {
		return properties.member().outcomeAliases().getOrDefault(TextUtils.lower(outcome), outcome);
	}

	// An unreadable date of death still means someone reported a death, so the member is not called.
	private static boolean isDeceased(MemberFields fields) {
		return RowReader.isPresent(fields.deceasedDate());
	}

	private Set<DataFlag> flags(MemberFields fields) {
		return Stream.of(
				flagIfUnreadable(fields.birthYear(), birthYear(fields), DataFlag.INVALID_BIRTH_YEAR),
				flagIfUnreadable(fields.riskScore(), riskScore(fields), DataFlag.INVALID_RISK_SCORE),
				flagIfUnreadable(fields.lastContactAt(), RowReader.instant(fields.lastContactAt()), DataFlag.INVALID_CONTACT_TIME),
				flagIfUnreadable(fields.deceasedDate(), RowReader.date(fields.deceasedDate()), DataFlag.INVALID_DECEASED_DATE))
				.flatMap(Optional::stream)
				.collect(Collectors.toUnmodifiableSet());
	}

	/** The source sent something, but we could not read a value from it. */
	private static Optional<DataFlag> flagIfUnreadable(JsonNode field, Optional<?> value, DataFlag flag) {
		return RowReader.isPresent(field) && value.isEmpty() ? Optional.of(flag) : Optional.empty();
	}
}
