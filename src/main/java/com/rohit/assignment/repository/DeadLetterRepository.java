package com.rohit.assignment.repository;

import java.util.List;
import java.util.UUID;

import com.rohit.assignment.model.RejectedRow;
import com.rohit.assignment.model.SourceType;

public interface DeadLetterRepository {

	void saveAll(String tenantId, UUID runId, SourceType source, List<RejectedRow> rows);
}
