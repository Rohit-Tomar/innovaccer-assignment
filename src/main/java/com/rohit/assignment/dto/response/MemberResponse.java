package com.rohit.assignment.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record MemberResponse(
		String memberId,
		List<String> memberIds,
		String firstName,
		String lastName,
		String sex,
		Integer birthYear,
		String preferredLanguage,
		String phone,
		String careManager,
		BigDecimal riskScore,
		List<String> openGaps,
		List<String> closedGaps,
		List<String> unknownGaps,
		Instant lastContactAt,
		String lastContactOutcome,
		boolean doNotContact,
		List<String> doNotContactReasons,
		LocalDate deceasedDate,
		List<String> dataFlags,
		LocalDate snapshotDate) {

	@Override
	public String toString() {
		return "MemberResponse[hidden]";
	}
}
