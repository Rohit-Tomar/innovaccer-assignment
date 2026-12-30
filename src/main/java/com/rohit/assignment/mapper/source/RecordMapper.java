package com.rohit.assignment.mapper.source;

import com.rohit.assignment.enums.SourceType;

import tools.jackson.databind.JsonNode;

/** Turns one raw row into our model. Each source and schema version has its own mapper. */
public interface RecordMapper<T> {

	SourceType source();

	String version();

	/** True when the rows carry no date of their own, so the page must say when it was exported. */
	default boolean needsSnapshotDate() {
		return false;
	}

	MappingResult<T> map(JsonNode row);
}
