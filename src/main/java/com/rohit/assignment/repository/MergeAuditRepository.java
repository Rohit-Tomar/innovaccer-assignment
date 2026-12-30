package com.rohit.assignment.repository;

import java.util.Collection;
import java.util.UUID;

public interface MergeAuditRepository {

	enum Decision {
		MERGED, SPLIT, REVIEW
	}

	/** Writes nothing when the last decision for these member IDs was the same, so rebuilds stay quiet. */
	void saveIfChanged(String tenantId, UUID runId, Collection<String> memberIds, Decision decision, String rule);
}
