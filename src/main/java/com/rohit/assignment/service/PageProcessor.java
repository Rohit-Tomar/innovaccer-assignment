package com.rohit.assignment.service;

import java.util.UUID;

import com.rohit.assignment.model.IngestBatch;
import com.rohit.assignment.model.IngestRun;

public interface PageProcessor {

	/** Handles one page in one transaction: either all of it is saved or none of it. */
	IngestRun process(String tenantId, UUID runId, IngestBatch batch);
}
