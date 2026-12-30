package com.rohit.assignment.service;

import com.rohit.assignment.exception.MemberNotFoundException;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.repository.GoldenRecordRepository;

import org.springframework.stereotype.Service;

@Service
public class MemberService {

	private final GoldenRecordRepository goldenRecords;

	public MemberService(GoldenRecordRepository goldenRecords) {
		this.goldenRecords = goldenRecords;
	}

	/** Any member ID of a merged person finds the same record. */
	public GoldenRecord find(String tenantId, String memberId) {
		return goldenRecords.findByAnyMemberId(tenantId, memberId).orElseThrow(MemberNotFoundException::new);
	}
}
