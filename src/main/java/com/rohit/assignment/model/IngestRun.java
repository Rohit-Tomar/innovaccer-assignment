package com.rohit.assignment.model;

import java.time.Instant;
import java.util.UUID;

public record IngestRun(UUID runId, SourceType source, Status status, int received, int inserted, int refreshed,
		int unchanged, int rejected, String errorType, Instant finishedAt) {

	public enum Status {
		SUCCESS, FAILED
	}

	public static IngestRun failed(UUID runId, SourceType source, int received, String errorType, Instant at) {
		return new IngestRun(runId, source, Status.FAILED, received, 0, 0, 0, 0, errorType, at);
	}
}
