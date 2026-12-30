package com.rohit.assignment.model;

import java.time.LocalDate;
import java.util.List;

import com.rohit.assignment.enums.SourceType;

import tools.jackson.databind.JsonNode;

public record IngestBatch(SourceType source, String schemaVersion, LocalDate snapshotDate, List<JsonNode> rows) {

	@Override
	public String toString() {
		return "IngestBatch[" + source + ", rows=" + rows.size() + "]";
	}
}
