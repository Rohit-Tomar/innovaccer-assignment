package com.rohit.assignment.service.impl;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.RecordMapper;
import com.rohit.assignment.model.IngestBatch;
import com.rohit.assignment.model.RejectedRow;
import com.rohit.assignment.model.SourceRecord;
import com.rohit.assignment.util.CanonicalJson;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import tools.jackson.databind.JsonNode;

/** The rows of one page, sorted into valid and rejected ones. A row sent twice is kept once. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
class MappedPage {

	private final IngestBatch batch;
	// Keyed by member and hash: Postgres refuses an upsert that contains the same key twice.
	private final Map<String, SourceRecord> valid = new LinkedHashMap<>();
	private final Map<String, RejectedRow> rejected = new LinkedHashMap<>();
	private int rejectedCount; // counts repeated bad rows too

	static MappedPage of(IngestBatch batch, RecordMapper<?> mapper) {
		MappedPage page = new MappedPage(batch);
		batch.rows().forEach(row -> page.add(row, mapper.map(row)));
		return page;
	}

	private void add(JsonNode row, MappingResult<?> result) {
		String hash = CanonicalJson.hash(row);
		if (result instanceof MappingResult.Rejected<?> bad) {
			rejected.put(hash, new RejectedRow(hash, row, bad.reason(), bad.field()));
			rejectedCount++;
		}
		else if (result instanceof MappingResult.Valid<?> good) {
			valid.put(good.memberId() + ' ' + hash, new SourceRecord(batch.source(), good.memberId(), hash, row,
					batch.schemaVersion(), good.asOf() != null ? good.asOf() : batch.snapshotDate()));
		}
	}

	List<SourceRecord> validRows() {
		return List.copyOf(valid.values());
	}

	Set<String> memberIds() {
		return valid.values().stream().map(SourceRecord::memberId).collect(Collectors.toSet());
	}

	/** In a fixed order, so two uploads with the same bad rows cannot deadlock. */
	List<RejectedRow> rejectedRows() {
		return rejected.values().stream().sorted(Comparator.comparing(RejectedRow::contentHash)).toList();
	}

	int rejectedCount() {
		return rejectedCount;
	}
}
