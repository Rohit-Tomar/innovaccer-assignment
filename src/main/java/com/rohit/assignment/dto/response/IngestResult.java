package com.rohit.assignment.dto.response;

import java.util.UUID;

import com.rohit.assignment.model.IngestRun;

/**
 * @param refreshed known rows that came back in a later snapshot
 * @param unchanged rows already saved; a full replay is all unchanged
 */
public record IngestResult(UUID runId, int received, int inserted, int refreshed, int unchanged, int rejected) {

	public static IngestResult of(IngestRun run) {
		return new IngestResult(run.runId(), run.received(), run.inserted(), run.refreshed(), run.unchanged(), run.rejected());
	}
}
