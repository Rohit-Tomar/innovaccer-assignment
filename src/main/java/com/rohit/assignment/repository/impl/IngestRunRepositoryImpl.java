package com.rohit.assignment.repository.impl;

import java.util.Optional;

import com.rohit.assignment.mapper.row.IngestRunRowMapper;
import com.rohit.assignment.model.IngestRun;
import com.rohit.assignment.repository.IngestRunRepository;
import com.rohit.assignment.util.JdbcUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class IngestRunRepositoryImpl implements IngestRunRepository {

	private final JdbcTemplate jdbc;
	private final IngestRunRowMapper rowMapper;

	@Override
	public void save(String tenantId, IngestRun run) {
		jdbc.update("""
				INSERT INTO ingest_run (tenant_id, run_id, source, status, received, inserted, refreshed, unchanged,
					rejected, error_type, finished_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
				""", tenantId, run.runId(), run.source().name(), run.status().name(), run.received(), run.inserted(),
				run.refreshed(), run.unchanged(), run.rejected(), run.errorType(),
				JdbcUtils.toUtc(run.finishedAt()));
	}

	@Override
	public Optional<IngestRun> findLatest(String tenantId) {
		return jdbc.query("SELECT * FROM ingest_run WHERE tenant_id = ? ORDER BY finished_at DESC, run_id LIMIT 1",
				rowMapper, tenantId).stream().findFirst();
	}
}
