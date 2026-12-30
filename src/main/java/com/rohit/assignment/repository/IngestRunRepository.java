package com.rohit.assignment.repository;

import java.util.Optional;

import com.rohit.assignment.model.IngestRun;

public interface IngestRunRepository {

	void save(String tenantId, IngestRun run);

	Optional<IngestRun> findLatest(String tenantId);
}
