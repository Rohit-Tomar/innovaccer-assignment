package com.rohit.assignment.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotNull;

import tools.jackson.databind.JsonNode;

public record ClaimFeedRequest(@NotNull List<JsonNode> data) {

	@Override
	public String toString() {
		return "ClaimFeedRequest[hidden]";
	}
}
