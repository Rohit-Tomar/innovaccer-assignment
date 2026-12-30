package com.rohit.assignment.model;

import java.time.Instant;
import java.util.UUID;

import com.rohit.assignment.enums.IngestStatus;
import com.rohit.assignment.enums.SourceType;

import lombok.Builder;

/** The outcome of one uploaded page. Counts that are not set are zero. */
@Builder
public record IngestRun(UUID runId, SourceType source, IngestStatus status, int received, int inserted, int refreshed,
		int unchanged, int rejected, String errorType, Instant finishedAt) {
}
