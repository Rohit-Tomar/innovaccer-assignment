package com.rohit.assignment.repository;

import java.time.Instant;

import com.rohit.assignment.model.WorklistFilter;
import com.rohit.assignment.model.WorklistPage;

public interface WorklistRepository {

	WorklistPage findRanked(String tenantId, WorklistFilter filter, Instant now);
}
