package com.rohit.assignment.model;

import java.time.LocalDate;

import com.rohit.assignment.enums.SourceType;

import tools.jackson.databind.JsonNode;

/** The original row as received. Golden records are always rebuilt from these. */
public record SourceRecord(SourceType source, String memberId, String contentHash, JsonNode raw, String schemaVersion,
		LocalDate snapshotDate) {

	@Override
	public String toString() {
		return "SourceRecord[" + source + ", hidden]";
	}
}
