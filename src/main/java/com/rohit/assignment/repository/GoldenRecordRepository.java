package com.rohit.assignment.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberIdentity;
import com.rohit.assignment.model.PersonKey;

public interface GoldenRecordRepository {

	List<MemberIdentity> findIdentities(String tenantId, Set<String> memberIds);

	List<MemberIdentity> findIdentitiesByPerson(String tenantId, Set<PersonKey> keys);

	/** Saves the rebuilt people and removes golden records that no member ID points to any more. */
	void replace(String tenantId, Collection<GoldenRecord> records, Collection<MemberIdentity> identities,
			Set<String> previousPrimaryIds);

	Optional<GoldenRecord> findByAnyMemberId(String tenantId, String memberId);
}
