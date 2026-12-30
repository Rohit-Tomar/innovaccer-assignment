package com.rohit.assignment.repository.impl;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.model.DeadLetter;
import com.rohit.assignment.model.RejectedRow;
import com.rohit.assignment.repository.DeadLetterRepository;
import com.rohit.assignment.util.RowReader;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Repository
@RequiredArgsConstructor
public class DeadLetterRepositoryImpl implements DeadLetterRepository {

	// DO NOTHING: replaying a page with a bad row must succeed, like any other replay.
	private static final String SAVE = """
			INSERT INTO dead_letter (tenant_id, source, content_hash, raw, reason, field, run_id)
			VALUES (?, ?, ?, ?::json, ?, ?, ?)
			ON CONFLICT (tenant_id, source, content_hash) DO NOTHING
			""";

	private static final String FIND_LATEST = """
			SELECT content_hash, source, raw, reason, field, run_id, created_at
			FROM dead_letter WHERE tenant_id = ? ORDER BY created_at DESC, content_hash LIMIT ?
			""";

	private final JdbcTemplate jdbc;
	private final JsonMapper json;
	private final AppProperties properties;

	@Override
	public void saveAll(String tenantId, UUID runId, SourceType source, List<RejectedRow> rows) {
		jdbc.batchUpdate(SAVE, rows, properties.ingest().batchSize(), (statement, row) -> {
			statement.setString(1, tenantId);
			statement.setString(2, source.name());
			statement.setString(3, row.contentHash());
			statement.setString(4, json.writeValueAsString(row.raw()));
			statement.setString(5, row.reason().name());
			statement.setString(6, row.field());
			statement.setObject(7, runId);
		});
	}

	@Override
	public List<DeadLetter> findLatest(String tenantId, int limit) {
		return jdbc.query(FIND_LATEST, (row, number) -> new DeadLetter(row.getString("content_hash"), row.getString("source"),
				usableId(row.getString("raw")), row.getString("reason"), row.getString("field"),
				row.getObject("run_id", UUID.class), row.getTimestamp("created_at").toInstant()), tenantId, limit);
	}

	/**
	 * Only the ID leaves this class, because the raw row holds names and phones. A broken ID field could contain
	 * anything, so only a well-formed ID is shown. Read here and not in SQL: Postgres fails on some escaped characters.
	 */
	private String usableId(String raw) {
		JsonNode row = json.readTree(raw);
		return Stream.of("member_id", "member_ref") // v1 and claims, then v2
				.map(row::get)
				.flatMap(field -> RowReader.text(field).stream())
				.filter(RowReader::isValidMemberId)
				.findFirst().orElse(null);
	}
}
