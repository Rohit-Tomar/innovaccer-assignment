package com.rohit.assignment.mapper.source.impl;

import java.util.Optional;

import com.rohit.assignment.enums.RejectReason;
import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.mapper.source.ClaimV1Row;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.MappingResult.Rejected;
import com.rohit.assignment.mapper.source.MappingResult.Valid;
import com.rohit.assignment.mapper.source.RecordMapper;
import com.rohit.assignment.model.ClaimRecord;
import com.rohit.assignment.util.RowReader;
import com.rohit.assignment.util.TextUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads the v1 recent-claims feed. */
@Component
@RequiredArgsConstructor
public class ClaimV1MapperImpl implements RecordMapper<ClaimRecord> {

	private final JsonMapper json;

	@Override
	public SourceType source() {
		return SourceType.CLAIMS;
	}

	@Override
	public String version() {
		return "v1";
	}

	@Override
	public MappingResult<ClaimRecord> map(JsonNode raw) {
		if (!raw.isObject()) {
			return new Rejected<>(RejectReason.NOT_AN_OBJECT, null);
		}
		ClaimV1Row row = json.treeToValue(raw, ClaimV1Row.class);
		Optional<Rejected<ClaimRecord>> problem = validate(row);
		if (problem.isPresent()) {
			return problem.get();
		}
		ClaimRecord claim = toClaim(row);
		return new Valid<>(claim.memberId(), claim);
	}

	private static Optional<Rejected<ClaimRecord>> validate(ClaimV1Row row) {
		Optional<String> memberId = RowReader.text(row.memberId());
		if (memberId.isEmpty()) {
			return reject(RejectReason.MISSING_FIELD, "member_id");
		}
		if (RowReader.text(row.code()).isEmpty()) {
			return reject(RejectReason.MISSING_FIELD, "code");
		}
		if (RowReader.date(row.serviceDate()).isEmpty()) {
			return reject(RejectReason.INVALID_FIELD, "service_date");
		}
		if (!RowReader.isValidMemberId(memberId.get())) {
			return reject(RejectReason.INVALID_FIELD, "member_id");
		}
		return Optional.empty();
	}

	private static Optional<Rejected<ClaimRecord>> reject(RejectReason reason, String field) {
		return Optional.of(new Rejected<>(reason, field));
	}

	/** Only for a valid row, so the required fields are there. */
	private static ClaimRecord toClaim(ClaimV1Row row) {
		return new ClaimRecord(
				RowReader.text(row.memberId()).orElseThrow(),
				RowReader.text(row.code()).map(TextUtils::upper).orElseThrow(),
				RowReader.date(row.serviceDate()).orElseThrow(),
				RowReader.date(row.receivedDate()).orElse(null),
				RowReader.text(row.note()).orElse(null));
	}
}
