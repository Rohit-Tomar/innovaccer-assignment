package com.rohit.assignment.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** @param calculatedAt the time used for "weeks since contact"; scores change as time passes */
public record WorklistResponse(Instant calculatedAt, long total, int page, int size, List<Item> items) {

	public record Item(
			String memberId,
			List<String> memberIds,
			BigDecimal priority,
			BigDecimal riskScore,
			int weeksSinceContact,
			List<String> openGaps,
			String firstName,
			String lastName,
			String phone,
			String preferredLanguage,
			String careManager,
			Instant lastContactAt,
			String lastContactOutcome,
			List<String> dataFlags) {

		@Override
		public String toString() {
			return "Item[hidden]";
		}
	}
}
