package com.rohit.assignment.model;

import com.rohit.assignment.enums.RejectReason;

import tools.jackson.databind.JsonNode;

public record RejectedRow(String contentHash, JsonNode raw, RejectReason reason, String field) {

	@Override
	public String toString() {
		return "RejectedRow[" + reason + ", " + field + "]";
	}
}
