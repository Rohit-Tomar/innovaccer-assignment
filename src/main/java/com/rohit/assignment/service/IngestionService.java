package com.rohit.assignment.service;

import com.rohit.assignment.model.IngestBatch;
import com.rohit.assignment.model.IngestRun;

public interface IngestionService {

	/** Loads one page. Sending the same page again changes nothing. */
	IngestRun ingest(String tenantId, IngestBatch batch);
}
