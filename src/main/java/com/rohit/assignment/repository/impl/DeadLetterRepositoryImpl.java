package com.rohit.assignment.repository.impl;

import java.util.List;
import java.util.UUID;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.model.RejectedRow;
import com.rohit.assignment.repository.DeadLetterRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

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
}
