package com.rohit.assignment.model;

import java.time.Instant;
import java.util.UUID;

import com.rohit.assignment.enums.IngestStatus;
import com.rohit.assignment.enums.SourceType;

public record IngestRun(UUID runId, SourceType source, IngestStatus status, int received, int inserted, int refreshed,
		int unchanged, int rejected, String errorType, Instant finishedAt) {

	public static IngestRun failed(UUID runId, SourceType source, int received, String errorType, Instant at) {
		return new IngestRun(runId, source, IngestStatus.FAILED, received, 0, 0, 0, 0, errorType, at);
	}
}
