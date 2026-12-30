package com.rohit.assignment.mapper.response;

import java.util.Collection;
import java.util.List;

import com.rohit.assignment.dto.response.MemberResponse;
import com.rohit.assignment.model.GoldenRecord;

import org.springframework.stereotype.Component;

@Component
public class MemberResponseMapper {

	public MemberResponse toResponse(GoldenRecord record) {
		return new MemberResponse(record.primaryMemberId(), record.memberIds(), record.firstName(), record.lastName(),
				record.sex(), record.birthYear(), record.preferredLanguage(), record.phone(), record.careManager(),
				record.riskScore(), record.openGaps(), record.closedGaps(), record.unknownGaps(), record.lastContactAt(),
				record.lastContactOutcome(), record.doNotContact(), names(record.doNotContactReasons()),
				record.deceasedDate(), names(record.dataFlags()), record.snapshotDate());
	}

	private static List<String> names(Collection<? extends Enum<?>> values) {
		return values.stream().map(Enum::name).sorted().toList();
	}
}
