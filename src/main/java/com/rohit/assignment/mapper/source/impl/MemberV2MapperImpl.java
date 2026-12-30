package com.rohit.assignment.mapper.source.impl;

import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.GapStatus;
import com.rohit.assignment.enums.OptOutStatus;
import com.rohit.assignment.enums.RejectReason;
import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.MappingResult.Rejected;
import com.rohit.assignment.mapper.source.MappingResult.Valid;
import com.rohit.assignment.mapper.source.MemberFields;
import com.rohit.assignment.mapper.source.MemberRecordFactory;
import com.rohit.assignment.mapper.source.MemberV2Row;
import com.rohit.assignment.mapper.source.OptOutReader;
import com.rohit.assignment.mapper.source.RecordMapper;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.util.RowReader;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;

/**
 * Reads the v2 member export. A v2 page has no export date; each row says when the vendor last changed it. A row
 * without that time cannot be compared with others, so it is set aside.
 */
@Component
@RequiredArgsConstructor
public class MemberV2MapperImpl implements RecordMapper<MemberRecord> {

	private final MemberRecordFactory factory;
	private final AppProperties properties;

	@Override
	public SourceType source() {
		return SourceType.MEMBERS;
	}

	@Override
	public String version() {
		return "v2";
	}

	@Override
	public MappingResult<MemberRecord> map(JsonNode raw) {
		if (!raw.isObject()) {
			return new Rejected<>(RejectReason.NOT_AN_OBJECT, null);
		}
		MemberV2Row row = MemberV2Row.of(raw);
		Optional<Rejected<MemberRecord>> problem = validate(row);
		if (problem.isPresent()) {
			return problem.get();
		}
		MemberRecord member = factory.create(toFields(row));
		return new Valid<>(member.memberId(), member, member.sourceUpdatedAt().atZone(ZoneOffset.UTC).toLocalDate());
	}

	private static Optional<Rejected<MemberRecord>> validate(MemberV2Row row) {
		Optional<String> memberId = RowReader.text(row.memberRef());
		if (memberId.isEmpty()) {
			return reject(RejectReason.MISSING_FIELD, "member_ref");
		}
		if (!RowReader.isValidMemberId(memberId.get())) {
			return reject(RejectReason.INVALID_FIELD, "member_ref");
		}
		if (!isGapList(row.gaps())) {
			return reject(RejectReason.INVALID_FIELD, "gaps");
		}
		if (RowReader.instant(row.sourceUpdatedAt()).isEmpty()) {
			return reject(RejectReason.INVALID_FIELD, "meta.source_updated_at");
		}
		return Optional.empty();
	}

	private static Optional<Rejected<MemberRecord>> reject(RejectReason reason, String field) {
		return Optional.of(new Rejected<>(reason, field));
	}

	/** Every gap needs a measure and a status we know; guessing could hide an open gap. */
	private static boolean isGapList(JsonNode field) {
		return field != null && field.isArray() && field.valueStream()
				.allMatch(gap -> RowReader.text(gap.get("measure")).isPresent() && status(gap).isPresent());
	}

	private static Optional<GapStatus> status(JsonNode gap) {
		return RowReader.text(gap.get("status")).flatMap(GapStatus::of);
	}

	/** Only for a valid row, so the required fields are there. */
	private MemberFields toFields(MemberV2Row row) {
		return MemberFields.builder()
				.memberId(RowReader.text(row.memberRef()).orElseThrow())
				.firstName(row.givenName())
				.lastName(row.familyName())
				.sex(row.sex())
				.birthYear(row.birthYear())
				.preferredLanguage(row.lang())
				.phone(row.phone())
				.careManager(row.assignedCm())
				.riskScore(row.riskScore())
				.openGaps(gaps(row, GapStatus.OPEN))
				.closedGaps(gaps(row, GapStatus.CLOSED))
				.lastContactAt(row.lastContactAt())
				.lastContactOutcome(row.lastContactOutcome())
				.optOut(optOut(row))
				.deceasedDate(row.deceasedOn())
				.sourceUpdatedAt(RowReader.instant(row.sourceUpdatedAt()).orElseThrow())
				.build();
	}

	private static List<String> gaps(MemberV2Row row, GapStatus wanted) {
		return row.gaps().valueStream()
				.filter(gap -> status(gap).orElseThrow() == wanted)
				.map(gap -> RowReader.text(gap.get("measure")).orElseThrow())
				.toList();
	}

	// v2 promises "granted" or "withdrawn" on every row. A blank is a vendor fault, so do not call until it is clear.
	private OptOutStatus optOut(MemberV2Row row) {
		OptOutStatus status = OptOutReader.read(row.outreachConsent(), properties.consent());
		return status == OptOutStatus.BLANK ? OptOutStatus.UNRECOGNISED : status;
	}
}
