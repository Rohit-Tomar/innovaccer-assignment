package com.rohit.assignment.repository;

import java.util.Collection;
import java.util.UUID;

import com.rohit.assignment.enums.MergeDecision;
import com.rohit.assignment.enums.MergeReason;

public interface MergeAuditRepository {

	/** Writes nothing when the last decision for these member IDs was the same, so rebuilds stay quiet. */
	void saveIfChanged(String tenantId, UUID runId, Collection<String> memberIds, MergeDecision decision, MergeReason reason);
}
