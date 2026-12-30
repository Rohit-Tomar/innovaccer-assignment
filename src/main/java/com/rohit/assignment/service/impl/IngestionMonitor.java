package com.rohit.assignment.service.impl;

import java.time.Duration;

import com.rohit.assignment.model.IngestRun;

import io.micrometer.core.instrument.MeterRegistry;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;

/** Log lines and metrics for uploads. They hold counts and codes only, never member data. */
@Slf4j
@Component
@RequiredArgsConstructor
class IngestionMonitor {

	private final MeterRegistry metrics;

	void pageIngested(String tenantId, IngestRun run, Duration duration) {
		log.atInfo()
				.addKeyValue("tenant", tenantId)
				.addKeyValue("runId", run.runId())
				.addKeyValue("source", run.source())
				.addKeyValue("received", run.received())
				.addKeyValue("inserted", run.inserted())
				.addKeyValue("refreshed", run.refreshed())
				.addKeyValue("unchanged", run.unchanged())
				.addKeyValue("rejected", run.rejected())
				.addKeyValue("durationMs", duration.toMillis())
				.log("Page ingested");
		countRows("inserted", run.inserted());
		countRows("refreshed", run.refreshed());
		countRows("unchanged", run.unchanged());
		countRows("rejected", run.rejected());
	}

	void pageFailed(String tenantId, IngestRun run) {
		log.atError()
				.addKeyValue("tenant", tenantId)
				.addKeyValue("runId", run.runId())
				.addKeyValue("source", run.source())
				.addKeyValue("errorType", run.errorType())
				.log("Page failed");
		metrics.counter("ingest.failed.pages").increment();
	}

	void failedRunNotSaved(IngestRun run) {
		log.atError().addKeyValue("runId", run.runId()).log("Could not record the failed run");
	}

	// No tenant label: /metrics needs no key, so it must not show which plans we serve.
	private void countRows(String result, int rows) {
		metrics.counter("ingest.rows", "result", result).increment(rows);
	}
}
