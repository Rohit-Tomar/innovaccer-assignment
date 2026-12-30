package com.rohit.assignment.mapper.source.impl;

import java.util.List;
import java.util.Optional;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.RejectReason;
import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.MappingResult.Rejected;
import com.rohit.assignment.mapper.source.MappingResult.Valid;
import com.rohit.assignment.mapper.source.MemberFields;
import com.rohit.assignment.mapper.source.MemberRecordFactory;
import com.rohit.assignment.mapper.source.MemberV1Row;
import com.rohit.assignment.mapper.source.OptOutReader;
import com.rohit.assignment.mapper.source.RecordMapper;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.util.RowReader;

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

	private final JsonMapper json;
	private final MemberRecordFactory factory;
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
	public boolean needsSnapshotDate() {
		return true;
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
		MemberRecord member = factory.create(toFields(row));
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
	private MemberFields toFields(MemberV1Row row) {
		return MemberFields.builder()
				.memberId(RowReader.text(row.memberId()).orElseThrow())
				.firstName(row.firstName())
				.lastName(row.lastName())
				.sex(row.sex())
				.birthYear(row.birthYear())
				.preferredLanguage(row.preferredLanguage())
				.phone(row.phone())
				.careManager(row.careManager())
				.riskScore(row.riskScore())
				.openGaps(row.openGaps().valueStream().map(JsonNode::asString).toList())
				.closedGaps(List.of()) // v1 lists open gaps only
				.lastContactAt(row.lastContactAt())
				.lastContactOutcome(row.lastContactOutcome())
				.optOut(OptOutReader.read(row.outreachOptOut(), properties.optOut()))
				.deceasedDate(row.deceasedDate())
				.build();
	}
}
