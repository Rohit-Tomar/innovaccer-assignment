package com.rohit.assignment.service;

import java.util.Set;
import java.util.UUID;

public interface GoldenRecordRebuilder {

	/** Builds the golden records of these members again from every saved source row. */
	void rebuild(String tenantId, UUID runId, Set<String> memberIds);
}
