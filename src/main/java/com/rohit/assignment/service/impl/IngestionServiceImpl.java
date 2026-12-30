package com.rohit.assignment.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

import com.rohit.assignment.concurrency.DeadlockRetry;
import com.rohit.assignment.concurrency.UploadLimiter;
import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.ErrorCode;
import com.rohit.assignment.enums.IngestStatus;
import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.exception.errors.InvalidRequestException;
import com.rohit.assignment.exception.errors.PageTooLargeException;
import com.rohit.assignment.exception.errors.ServiceBusyException;
import com.rohit.assignment.mapper.source.MapperRegistry;
import com.rohit.assignment.mapper.source.RecordMapper;
import com.rohit.assignment.model.IngestBatch;
import com.rohit.assignment.model.IngestRun;
import com.rohit.assignment.repository.IngestRunRepository;
import com.rohit.assignment.service.IngestionService;
import com.rohit.assignment.service.PageProcessor;
import com.rohit.assignment.util.SqlStates;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

/**
 * Limits, retries and failure records around one page. It has no transaction of its own: a retry needs a fresh
 * transaction, and a FAILED run must survive the rollback of the page.
 */
@Service
@RequiredArgsConstructor
public class IngestionServiceImpl implements IngestionService {

	private final PageProcessor processor;
	private final MapperRegistry mappers;
	private final IngestRunRepository runs;
	private final UploadLimiter uploadLimiter;
	private final DeadlockRetry deadlockRetry;
	private final IngestionMonitor monitor;
	private final AppProperties properties;
	private final Clock clock;

	@Override
	public IngestRun ingest(String tenantId, IngestBatch batch) {
		validate(batch);
		return uploadLimiter.run(() -> processPage(tenantId, batch));
	}

	/** Stops a bad page before it uses a permit or a database connection. */
	private void validate(IngestBatch batch) {
		if (batch.rows().size() > properties.ingest().maxRows()) {
			throw new PageTooLargeException();
		}
		RecordMapper<?> mapper = mappers.get(batch.source(), batch.schemaVersion()); // throws when the version is unknown
		if (isSwitchedOff(batch)) {
			throw new InvalidRequestException(ErrorCode.SCHEMA_VERSION_OFF, "schemaVersion");
		}
		if (mapper.needsSnapshotDate() && batch.snapshotDate() == null) {
			throw new InvalidRequestException(ErrorCode.INVALID_FIELD, "snapshotDate");
		}
	}

	/** Only new pages are refused. Saved rows of that version still count, so nobody drops off the call list. */
	private boolean isSwitchedOff(IngestBatch batch) {
		return batch.source() == SourceType.MEMBERS
				&& !properties.ingest().memberSchemaVersions().contains(batch.schemaVersion());
	}

	private IngestRun processPage(String tenantId, IngestBatch batch) {
		UUID runId = UUID.randomUUID();
		long startedAt = System.nanoTime();
		try {
			IngestRun run = deadlockRetry.run(() -> processor.process(tenantId, runId, batch));
			monitor.pageIngested(tenantId, run, Duration.ofNanos(System.nanoTime() - startedAt));
			return run;
		}
		catch (RuntimeException error) {
			recordFailure(tenantId, failedRun(runId, batch, error));
			throw toCallerError(error);
		}
	}

	/** Runs after the rollback, so it reuses the freed connection instead of needing a second one. */
	private void recordFailure(String tenantId, IngestRun run) {
		monitor.pageFailed(tenantId, run);
		try {
			runs.save(tenantId, run);
		}
		catch (RuntimeException databaseDown) {
			monitor.failedRunNotSaved(run); // the caller must still get the first error, not this one
		}
	}

	private IngestRun failedRun(UUID runId, IngestBatch batch, RuntimeException error) {
		return IngestRun.builder()
				.runId(runId)
				.source(batch.source())
				.status(IngestStatus.FAILED)
				.received(batch.rows().size())
				.errorType(SqlStates.describe(error))
				.finishedAt(clock.instant())
				.build();
	}

	/** Deadlocks and timeouts pass with time, so the caller is told to send the same page again. */
	private static RuntimeException toCallerError(RuntimeException error) {
		return SqlStates.isDeadlock(error) || SqlStates.isTimeout(error) ? new ServiceBusyException() : error;
	}
}
