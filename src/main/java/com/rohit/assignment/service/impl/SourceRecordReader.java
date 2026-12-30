package com.rohit.assignment.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.mapper.source.MapperRegistry;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.RecordMapper;
import com.rohit.assignment.model.ClaimRecord;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberVersion;
import com.rohit.assignment.model.SourceRecord;
import com.rohit.assignment.repository.SourceRecordRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** Loads saved source rows and maps them again with the mapper of the version they were sent in. */
@Component
@RequiredArgsConstructor
class SourceRecordReader {

	private final SourceRecordRepository sourceRecords;
	private final MapperRegistry mappers;

	List<MemberHistory> readMembers(String tenantId, Set<String> memberIds) {
		Map<String, List<MemberVersion>> versionsByMember = sourceRecords
				.findByMembers(tenantId, SourceType.MEMBERS, memberIds).stream()
				.map(this::toMemberVersion)
				.collect(Collectors.groupingBy(version -> version.member().memberId()));
		return versionsByMember.entrySet().stream()
				.map(entry -> new MemberHistory(entry.getKey(), entry.getValue()))
				.toList();
	}

	Map<String, List<ClaimRecord>> readClaimsByMember(String tenantId, Set<String> memberIds) {
		return sourceRecords.findByMembers(tenantId, SourceType.CLAIMS, memberIds).stream()
				.map(row -> map(mappers.claims(row.schemaVersion()), row))
				.collect(Collectors.groupingBy(ClaimRecord::memberId));
	}

	private MemberVersion toMemberVersion(SourceRecord row) {
		return new MemberVersion(map(mappers.members(row.schemaVersion()), row), row.snapshotDate(), row.contentHash());
	}

	private static <T> T map(RecordMapper<T> mapper, SourceRecord row) {
		if (mapper.map(row.raw()) instanceof MappingResult.Valid<T> valid) {
			return valid.value();
		}
		throw new IllegalStateException("A saved row no longer maps with " + mapper.version());
	}
}
