package com.rohit.assignment.mapper.source;

import java.time.Instant;
import java.util.List;

import com.rohit.assignment.enums.OptOutStatus;

import lombok.Builder;

import tools.jackson.databind.JsonNode;

/**
 * A member row after its version's mapper found each field, but before the values are cleaned. Every export version is
 * turned into this one shape, so the cleaning rules exist only once.
 *
 * @param sourceUpdatedAt when the vendor last changed the row; null when that version does not say
 */
@Builder
public record MemberFields(
		String memberId,
		JsonNode firstName,
		JsonNode lastName,
		JsonNode sex,
		JsonNode birthYear,
		JsonNode preferredLanguage,
		JsonNode phone,
		JsonNode careManager,
		JsonNode riskScore,
		List<String> openGaps,
		List<String> closedGaps,
		JsonNode lastContactAt,
		JsonNode lastContactOutcome,
		OptOutStatus optOut,
		JsonNode deceasedDate,
		Instant sourceUpdatedAt) {

	@Override
	public String toString() {
		return "MemberFields[hidden]";
	}

	/** Lombok writes the rest of this class. */
	public static class MemberFieldsBuilder {

		/** Lombok would print every value here, and they are PHI. */
		@Override
		public String toString() {
			return "MemberFields.Builder[hidden]";
		}
	}
}
