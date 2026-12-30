package com.rohit.assignment.mapper.source;

import com.rohit.assignment.enums.SourceType;

import tools.jackson.databind.JsonNode;

/** Turns one raw row into our model. Each source and schema version has its own mapper. */
public interface RecordMapper<T> {

	SourceType source();

	String version();

	MappingResult<T> map(JsonNode row);
}
