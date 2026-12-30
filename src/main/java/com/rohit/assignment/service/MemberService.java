package com.rohit.assignment.service;

import com.rohit.assignment.model.GoldenRecord;

public interface MemberService {

	/** Any member ID of a merged person finds the same record. */
	GoldenRecord find(String tenantId, String memberId);
}
