package com.rohit.assignment.mapper.source;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/**
 * A member row exactly as the v1 export sends it. Fields stay raw JSON, so one bad value never makes reading the
 * whole row fail. A missing field is null.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record MemberV1Row(
		JsonNode memberId,
		JsonNode firstName,
		JsonNode lastName,
		JsonNode sex,
		JsonNode birthYear,
		JsonNode preferredLanguage,
		JsonNode phone,
		JsonNode careManager,
		JsonNode riskScore,
		JsonNode openGaps,
		JsonNode lastContactAt,
		JsonNode lastContactOutcome,
		JsonNode outreachOptOut,
		JsonNode deceasedDate) {

	@Override
	public String toString() {
		return "MemberV1Row[hidden]";
	}
}
