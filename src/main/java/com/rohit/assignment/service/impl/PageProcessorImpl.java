package com.rohit.assignment.service.impl;

import java.time.Clock;
import java.util.UUID;

import com.rohit.assignment.enums.IngestStatus;
import com.rohit.assignment.lock.RecordLock;
import com.rohit.assignment.mapper.source.MapperRegistry;
import com.rohit.assignment.model.IngestBatch;
import com.rohit.assignment.model.IngestRun;
import com.rohit.assignment.model.SaveResult;
import com.rohit.assignment.repository.DeadLetterRepository;
import com.rohit.assignment.repository.IngestRunRepository;
import com.rohit.assignment.repository.SourceRecordRepository;
import com.rohit.assignment.service.GoldenRecordRebuilder;
import com.rohit.assignment.service.PageProcessor;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PageProcessorImpl implements PageProcessor {

	private final MapperRegistry mappers;
	private final RecordLock lock;
	private final SourceRecordRepository sourceRecords;
	private final GoldenRecordRebuilder rebuilder;
	private final DeadLetterRepository deadLetters;
	private final IngestRunRepository runs;
	private final Clock clock;

	// READ COMMITTED lets each statement after the lock see what the previous lock holder committed.
	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED, timeoutString = "${app.ingest.transaction-timeout-seconds}")
	public IngestRun process(String tenantId, UUID runId, IngestBatch batch) {
		MappedPage page = MappedPage.of(batch, mappers.get(batch.source(), batch.schemaVersion()));

		lock.lockMembers(tenantId, page.memberIds());
		SaveResult saved = sourceRecords.saveAll(tenantId, page.validRows());
		rebuilder.rebuild(tenantId, runId, saved.changedMemberIds());
		deadLetters.saveAll(tenantId, runId, batch.source(), page.rejectedRows()); // only after all locks are taken

		IngestRun run = successfulRun(runId, batch, page, saved);
		runs.save(tenantId, run);
		return run;
	}

	private IngestRun successfulRun(UUID runId, IngestBatch batch, MappedPage page, SaveResult saved) {
		int received = batch.rows().size();
		return IngestRun.builder()
				.runId(runId)
				.source(batch.source())
				.status(IngestStatus.SUCCESS)
				.received(received)
				.inserted(saved.inserted())
				.refreshed(saved.refreshed())
				.unchanged(received - page.rejectedCount() - saved.inserted() - saved.refreshed())
				.rejected(page.rejectedCount())
				.finishedAt(clock.instant())
				.build();
	}
}
