package com.rohit.assignment.dto.response;

import java.util.UUID;

/**
 * @param refreshed known rows that came back in a later snapshot
 * @param unchanged rows already saved; a full replay is all unchanged
 */
public record IngestResult(UUID runId, int received, int inserted, int refreshed, int unchanged, int rejected) {
}
