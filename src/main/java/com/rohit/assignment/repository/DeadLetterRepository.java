package com.rohit.assignment.repository;

import java.util.List;
import java.util.UUID;

import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.model.DeadLetter;
import com.rohit.assignment.model.RejectedRow;

public interface DeadLetterRepository {

	void saveAll(String tenantId, UUID runId, SourceType source, List<RejectedRow> rows);

	/** The newest rows first. */
	List<DeadLetter> findLatest(String tenantId, int limit);
}
