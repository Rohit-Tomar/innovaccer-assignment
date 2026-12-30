package com.rohit.assignment.dto.request;

import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotNull;

import tools.jackson.databind.JsonNode;

/**
 * A member export page, exactly as the vendor sends it. Rows stay raw, so one bad row cannot reject the page.
 *
 * @param version sent from v2 on
 * @param snapshotDate sent in v1 only; v2 rows carry their own time
 */
public record MemberPageRequest(Integer version, @JsonProperty("snapshot_date") LocalDate snapshotDate,
		@NotNull List<JsonNode> data) {

	@Override
	public String toString() {
		return "MemberPageRequest[hidden]";
	}
}
