package com.rohit.assignment.mapper.source.impl;

import java.time.LocalDate;
import java.util.Locale;

import com.rohit.assignment.enums.RejectReason;
import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.RecordMapper;
import com.rohit.assignment.model.ClaimRecord;
import com.rohit.assignment.util.RowReader;

import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;

/** Reads the v1 recent-claims feed. */
@Component
public class ClaimV1MapperImpl implements RecordMapper<ClaimRecord> {

	@Override
	public SourceType source() {
		return SourceType.CLAIMS;
	}

	@Override
	public String version() {
		return "v1";
	}

	@Override
	public MappingResult<ClaimRecord> map(JsonNode row) {
		if (!row.isObject()) {
			return new MappingResult.Rejected<>(RejectReason.NOT_AN_OBJECT, null);
		}
		String memberId = RowReader.text(row, "member_id");
		String code = RowReader.text(row, "code");
		LocalDate serviceDate = RowReader.date(RowReader.text(row, "service_date"));
		if (memberId == null || code == null) {
			return new MappingResult.Rejected<>(RejectReason.MISSING_FIELD, memberId == null ? "member_id" : "code");
		}
		if (!RowReader.isValidMemberId(memberId) || serviceDate == null) {
			return new MappingResult.Rejected<>(RejectReason.INVALID_FIELD, serviceDate == null ? "service_date" : "member_id");
		}
		return new MappingResult.Valid<>(memberId, new ClaimRecord(memberId, code.toUpperCase(Locale.ROOT), serviceDate,
				RowReader.date(RowReader.text(row, "received_date")), RowReader.text(row, "note")));
	}
}
