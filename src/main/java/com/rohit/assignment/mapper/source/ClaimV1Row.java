package com.rohit.assignment.mapper.source;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** A claim row exactly as the v1 feed sends it. A missing field is null. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ClaimV1Row(JsonNode memberId, JsonNode code, JsonNode serviceDate, JsonNode receivedDate, JsonNode note) {

	@Override
	public String toString() {
		return "ClaimV1Row[hidden]";
	}
}
