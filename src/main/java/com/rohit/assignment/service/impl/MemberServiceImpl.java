package com.rohit.assignment.service.impl;

import com.rohit.assignment.exception.errors.MemberNotFoundException;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.repository.GoldenRecordRepository;
import com.rohit.assignment.service.MemberService;

import org.springframework.stereotype.Service;

@Service
public class MemberServiceImpl implements MemberService {

	private final GoldenRecordRepository goldenRecords;

	public MemberServiceImpl(GoldenRecordRepository goldenRecords) {
		this.goldenRecords = goldenRecords;
	}

	/** Any member ID of a merged person finds the same record. */
	public GoldenRecord find(String tenantId, String memberId) {
		return goldenRecords.findByAnyMemberId(tenantId, memberId).orElseThrow(MemberNotFoundException::new);
	}
}
