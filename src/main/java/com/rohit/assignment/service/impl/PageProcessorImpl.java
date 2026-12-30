package com.rohit.assignment.service.impl;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.rohit.assignment.enums.IngestStatus;
import com.rohit.assignment.lock.RecordLock;
import com.rohit.assignment.mapper.source.MapperRegistry;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.RecordMapper;
import com.rohit.assignment.model.IngestBatch;
import com.rohit.assignment.model.IngestRun;
import com.rohit.assignment.model.RejectedRow;
import com.rohit.assignment.model.SaveResult;
import com.rohit.assignment.model.SourceRecord;
import com.rohit.assignment.repository.DeadLetterRepository;
import com.rohit.assignment.repository.IngestRunRepository;
import com.rohit.assignment.repository.SourceRecordRepository;
import com.rohit.assignment.service.GoldenRecordRebuilder;
import com.rohit.assignment.service.PageProcessor;
import com.rohit.assignment.util.CanonicalJson;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;

/** Handles one page in one transaction: either all of it is saved or none of it. */
@Service
public class PageProcessorImpl implements PageProcessor {

	private final MapperRegistry mappers;
	private final RecordLock lock;
	private final SourceRecordRepository sourceRecords;
	private final GoldenRecordRebuilder rebuilder;
	private final DeadLetterRepository deadLetters;
	private final IngestRunRepository runs;
	private final Clock clock;

	public PageProcessorImpl(MapperRegistry mappers, RecordLock lock, SourceRecordRepository sourceRecords,
			GoldenRecordRebuilder rebuilder, DeadLetterRepository deadLetters, IngestRunRepository runs, Clock clock) {
		this.mappers = mappers;
		this.lock = lock;
		this.sourceRecords = sourceRecords;
		this.rebuilder = rebuilder;
		this.deadLetters = deadLetters;
		this.runs = runs;
		this.clock = clock;
	}

	// READ COMMITTED lets each statement after the lock see what the previous lock holder committed.
	@Transactional(isolation = Isolation.READ_COMMITTED, timeoutString = "${app.ingest.transaction-timeout-seconds}")
	public IngestRun process(String tenantId, UUID runId, IngestBatch batch) {
		RecordMapper<?> mapper = mappers.get(batch.source(), batch.schemaVersion());
		// Keyed by member and hash: Postgres refuses an upsert that contains the same key twice.
		Map<String, SourceRecord> valid = new LinkedHashMap<>();
		Map<String, RejectedRow> rejected = new LinkedHashMap<>();
		int rejectedCount = 0;
		for (JsonNode row : batch.rows()) {
			String hash = CanonicalJson.hash(row);
			MappingResult<?> result = mapper.map(row);
			if (result instanceof MappingResult.Rejected<?> bad) {
				rejected.put(hash, new RejectedRow(hash, row, bad.reason(), bad.field()));
				rejectedCount++;
			}
			else if (result instanceof MappingResult.Valid<?> good) {
				valid.put(good.memberId() + ' ' + hash, new SourceRecord(batch.source(), good.memberId(), hash, row,
						batch.schemaVersion(), batch.snapshotDate()));
			}
		}

		lock.lockMembers(tenantId, valid.values().stream().map(SourceRecord::memberId).collect(Collectors.toSet()));
		SaveResult saved = sourceRecords.saveAll(tenantId, List.copyOf(valid.values()));
		rebuilder.rebuild(tenantId, runId, saved.changedMemberIds());

		// Saved after all locks and in a fixed order, so two uploads with the same bad rows cannot deadlock.
		List<RejectedRow> deadRows = new ArrayList<>(rejected.values());
		deadRows.sort(Comparator.comparing(RejectedRow::contentHash));
		deadLetters.saveAll(tenantId, runId, batch.source(), deadRows);

		int received = batch.rows().size();
		int unchanged = received - rejectedCount - saved.inserted() - saved.refreshed();
		IngestRun run = new IngestRun(runId, batch.source(), IngestStatus.SUCCESS, received, saved.inserted(),
				saved.refreshed(), unchanged, rejectedCount, null, clock.instant());
		runs.save(tenantId, run);
		return run;
	}
}
