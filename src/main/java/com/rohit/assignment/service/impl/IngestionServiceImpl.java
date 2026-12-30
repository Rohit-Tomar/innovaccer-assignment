package com.rohit.assignment.service.impl;

import java.time.Clock;
import java.util.UUID;
import java.util.concurrent.Semaphore;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.exception.errors.PageTooLargeException;
import com.rohit.assignment.exception.errors.ServiceBusyException;
import com.rohit.assignment.mapper.source.MapperRegistry;
import com.rohit.assignment.model.IngestBatch;
import com.rohit.assignment.model.IngestRun;
import com.rohit.assignment.repository.IngestRunRepository;
import com.rohit.assignment.service.IngestionService;
import com.rohit.assignment.service.PageProcessor;
import com.rohit.assignment.util.SqlStates;

import io.micrometer.core.instrument.MeterRegistry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionTimedOutException;

/**
 * Limits, retries and failure records around one page. It has no transaction of its own: a retry needs a fresh
 * transaction, and a FAILED run must survive the rollback of the page.
 */
@Service
public class IngestionServiceImpl implements IngestionService {

	private static final Logger log = LoggerFactory.getLogger(IngestionServiceImpl.class);

	private final PageProcessor processor;
	private final MapperRegistry mappers;
	private final IngestRunRepository runs;
	private final Clock clock;
	private final AppProperties.Ingest settings;
	private final Semaphore permits;
	private final MeterRegistry metrics;

	public IngestionServiceImpl(PageProcessor processor, MapperRegistry mappers, IngestRunRepository runs, Clock clock,
			AppProperties properties, MeterRegistry metrics) {
		this.processor = processor;
		this.mappers = mappers;
		this.runs = runs;
		this.clock = clock;
		this.settings = properties.ingest();
		this.metrics = metrics;
		this.permits = new Semaphore(settings.maxParallel());
	}

	public IngestRun ingest(String tenantId, IngestBatch batch) {
		if (batch.rows().size() > settings.maxRows()) {
			throw new PageTooLargeException();
		}
		mappers.get(batch.source(), batch.schemaVersion()); // unknown version: stop before using a connection

		// Taken before any database connection, so waiting uploads can never use up the pool that reads need.
		if (!permits.tryAcquire()) {
			throw new ServiceBusyException();
		}
		try {
			return processWithRetry(tenantId, batch);
		}
		finally {
			permits.release();
		}
	}

	private IngestRun processWithRetry(String tenantId, IngestBatch batch) {
		UUID runId = UUID.randomUUID();
		long startedAt = System.nanoTime();
		for (int attempt = 0;; attempt++) {
			try {
				IngestRun run = processor.process(tenantId, runId, batch);
				log.atInfo().addKeyValue("tenant", tenantId).addKeyValue("runId", runId)
						.addKeyValue("source", batch.source()).addKeyValue("received", run.received())
						.addKeyValue("inserted", run.inserted()).addKeyValue("refreshed", run.refreshed())
						.addKeyValue("unchanged", run.unchanged()).addKeyValue("rejected", run.rejected())
						.addKeyValue("durationMs", (System.nanoTime() - startedAt) / 1_000_000).log("Page ingested");
				countRows("inserted", run.inserted());
				countRows("refreshed", run.refreshed());
				countRows("unchanged", run.unchanged());
				countRows("rejected", run.rejected());
				return run;
			}
			catch (RuntimeException error) {
				String state = SqlStates.of(error);
				// Only a deadlock is retried. Retrying a lock timeout would make the caller wait several times longer.
				if (SqlStates.DEADLOCK.equals(state) && attempt < settings.deadlockRetries()) {
					continue;
				}
				String errorType = state != null ? "SQL_" + state : error.getClass().getSimpleName();
				recordFailure(tenantId, IngestRun.failed(runId, batch.source(), batch.rows().size(), errorType, clock.instant()));
				boolean timedOut = SqlStates.LOCK_TIMEOUT.equals(state) || SqlStates.QUERY_CANCELED.equals(state)
						|| error instanceof TransactionTimedOutException;
				if (timedOut || SqlStates.DEADLOCK.equals(state)) {
					throw new ServiceBusyException();
				}
				throw error;
			}
		}
	}

	// No tenant label: /metrics needs no key, so it must not show which plans we serve.
	private void countRows(String result, int rows) {
		metrics.counter("ingest.rows", "result", result).increment(rows);
	}

	/** Runs after the rollback, so it reuses the freed connection instead of needing a second one. */
	private void recordFailure(String tenantId, IngestRun run) {
		log.atError().addKeyValue("tenant", tenantId).addKeyValue("runId", run.runId())
				.addKeyValue("source", run.source()).addKeyValue("errorType", run.errorType()).log("Page failed");
		metrics.counter("ingest.failed.pages").increment();
		try {
			runs.save(tenantId, run);
		}
		catch (RuntimeException databaseDown) {
			log.atError().addKeyValue("runId", run.runId()).log("Could not record the failed run");
		}
	}
}
