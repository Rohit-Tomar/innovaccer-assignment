package com.rohit.assignment.repository;

import java.util.List;
import java.util.Set;

import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.model.SaveResult;
import com.rohit.assignment.model.SourceRecord;

public interface SourceRecordRepository {

	/** Saves rows we have not seen. Rows must be unique by member ID and hash. */
	SaveResult saveAll(String tenantId, List<SourceRecord> rows);

	List<SourceRecord> findByMembers(String tenantId, SourceType source, Set<String> memberIds);
}
