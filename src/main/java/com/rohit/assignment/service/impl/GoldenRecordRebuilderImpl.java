package com.rohit.assignment.service.impl;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.rohit.assignment.lock.RecordLock;
import com.rohit.assignment.matching.PersonGroup;
import com.rohit.assignment.matching.PersonGrouper;
import com.rohit.assignment.matching.PersonKeyFactory;
import com.rohit.assignment.model.ClaimRecord;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberIdentity;
import com.rohit.assignment.model.PersonKey;
import com.rohit.assignment.repository.GoldenRecordRepository;
import com.rohit.assignment.rule.GoldenRecordFactory;
import com.rohit.assignment.service.GoldenRecordRebuilder;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rebuilds golden records from every saved source row. Because nothing is patched in place, arrival order does not
 * matter and a wrong merge can be undone. Can also be called alone after a rule or mapper changes.
 */
@Service
@RequiredArgsConstructor
public class GoldenRecordRebuilderImpl implements GoldenRecordRebuilder {

	private final RecordLock lock;
	private final SourceRecordReader reader;
	private final PersonKeyFactory personKeys;
	private final PersonGrouper grouper;
	private final GoldenRecordFactory factory;
	private final GoldenRecordRepository goldenRecords;
	private final MergeAuditor auditor;

	@Override
	@Transactional(isolation = Isolation.READ_COMMITTED, timeoutString = "${app.ingest.transaction-timeout-seconds}")
	public void rebuild(String tenantId, UUID runId, Set<String> memberIds) {
		if (memberIds.isEmpty()) {
			return;
		}
		Set<PersonKey> lockedKeys = lockMembersAndPersons(tenantId, memberIds);

		// Read again in new statements. While we waited for the lock, another page may have saved the same person.
		Set<String> affected = withMembersOfSamePersons(tenantId, memberIds, lockedKeys);
		List<MemberIdentity> before = goldenRecords.findIdentities(tenantId, affected);
		List<MemberHistory> members = reader.readMembers(tenantId, affected);
		if (members.isEmpty()) {
			return; // only claims so far; they are applied when the member arrives
		}

		Map<String, PersonKey> keyByMember = keyByMember(members);
		List<PersonGroup> people = groupPeople(members, keyByMember);
		List<GoldenRecord> records = buildRecords(people, reader.readClaimsByMember(tenantId, affected));
		goldenRecords.replace(tenantId, records, identitiesOf(records, keyByMember), primaryIdsOf(before));
		auditor.audit(tenantId, runId, before, people);
	}

	/** Always members first, then persons: one order for everybody is what prevents deadlocks. */
	private Set<PersonKey> lockMembersAndPersons(String tenantId, Set<String> memberIds) {
		lock.lockMembers(tenantId, memberIds); // already held during an ingest, then this does nothing
		Set<PersonKey> keys = oldAndNewKeys(tenantId, memberIds);
		lock.lockPersons(tenantId, keys);
		return keys;
	}

	/** Both are needed: a changed phone number affects the old and the new group of people. */
	private Set<PersonKey> oldAndNewKeys(String tenantId, Set<String> memberIds) {
		Set<PersonKey> keys = new HashSet<>();
		goldenRecords.findIdentities(tenantId, memberIds).stream()
				.map(MemberIdentity::personKey)
				.filter(Objects::nonNull)
				.forEach(keys::add);
		keys.addAll(keyByMember(reader.readMembers(tenantId, memberIds)).values());
		return keys;
	}

	private Set<String> withMembersOfSamePersons(String tenantId, Set<String> memberIds, Set<PersonKey> keys) {
		Set<String> affected = new TreeSet<>(memberIds);
		goldenRecords.findIdentitiesByPerson(tenantId, keys).forEach(identity -> affected.add(identity.memberId()));
		return affected;
	}

	/** Members without enough data for a person key are left out. */
	private Map<String, PersonKey> keyByMember(List<MemberHistory> members) {
		Map<String, PersonKey> keys = new HashMap<>();
		members.forEach(member -> personKeys.create(member).ifPresent(key -> keys.put(member.memberId(), key)));
		return keys;
	}

	/** Only members with the same person key can be one person. A member without a key always stays alone. */
	private List<PersonGroup> groupPeople(List<MemberHistory> members, Map<String, PersonKey> keyByMember) {
		Stream<PersonGroup> withoutKey = members.stream()
				.filter(member -> !keyByMember.containsKey(member.memberId()))
				.map(member -> new PersonGroup(List.of(member), List.of()));
		Stream<PersonGroup> withKey = members.stream()
				.filter(member -> keyByMember.containsKey(member.memberId()))
				.collect(Collectors.groupingBy(member -> keyByMember.get(member.memberId())))
				.values().stream()
				.flatMap(candidates -> grouper.group(candidates).stream());
		return Stream.concat(withoutKey, withKey).toList();
	}

	private List<GoldenRecord> buildRecords(List<PersonGroup> people, Map<String, List<ClaimRecord>> claimsByMember) {
		return people.stream().map(person -> factory.build(person, claimsOf(person, claimsByMember))).toList();
	}

	private static List<ClaimRecord> claimsOf(PersonGroup person, Map<String, List<ClaimRecord>> claimsByMember) {
		return person.memberIds().stream()
				.map(id -> claimsByMember.getOrDefault(id, List.of()))
				.flatMap(Collection::stream)
				.toList();
	}

	private static List<MemberIdentity> identitiesOf(List<GoldenRecord> records, Map<String, PersonKey> keyByMember) {
		return records.stream()
				.flatMap(record -> record.memberIds().stream()
						.map(id -> new MemberIdentity(id, record.primaryMemberId(), keyByMember.get(id))))
				.toList();
	}

	private static Set<String> primaryIdsOf(List<MemberIdentity> identities) {
		return identities.stream().map(MemberIdentity::primaryMemberId).collect(Collectors.toSet());
	}
}
