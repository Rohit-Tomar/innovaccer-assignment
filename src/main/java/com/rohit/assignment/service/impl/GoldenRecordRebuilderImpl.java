package com.rohit.assignment.service.impl;

import java.util.ArrayList;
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

import com.rohit.assignment.enums.MergeDecision;
import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.lock.RecordLock;
import com.rohit.assignment.mapper.source.MapperRegistry;
import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.RecordMapper;
import com.rohit.assignment.matching.PersonGroup;
import com.rohit.assignment.matching.PersonGrouper;
import com.rohit.assignment.matching.PersonKeyFactory;
import com.rohit.assignment.model.ClaimRecord;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberIdentity;
import com.rohit.assignment.model.MemberVersion;
import com.rohit.assignment.model.PersonKey;
import com.rohit.assignment.model.SourceRecord;
import com.rohit.assignment.repository.GoldenRecordRepository;
import com.rohit.assignment.repository.MergeAuditRepository;
import com.rohit.assignment.repository.SourceRecordRepository;
import com.rohit.assignment.rule.GoldenRecordFactory;
import com.rohit.assignment.service.GoldenRecordRebuilder;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rebuilds golden records from every saved source row. Because nothing is patched in place, arrival order does not
 * matter and a wrong merge can be undone. Can also be called alone after a rule or mapper changes.
 */
@Service
public class GoldenRecordRebuilderImpl implements GoldenRecordRebuilder {

	private final RecordLock lock;
	private final MapperRegistry mappers;
	private final PersonKeyFactory personKeys;
	private final PersonGrouper grouper;
	private final GoldenRecordFactory factory;
	private final SourceRecordRepository sourceRecords;
	private final GoldenRecordRepository goldenRecords;
	private final MergeAuditRepository audit;

	public GoldenRecordRebuilderImpl(RecordLock lock, MapperRegistry mappers, PersonKeyFactory personKeys,
			PersonGrouper grouper, GoldenRecordFactory factory, SourceRecordRepository sourceRecords,
			GoldenRecordRepository goldenRecords, MergeAuditRepository audit) {
		this.lock = lock;
		this.mappers = mappers;
		this.personKeys = personKeys;
		this.grouper = grouper;
		this.factory = factory;
		this.sourceRecords = sourceRecords;
		this.goldenRecords = goldenRecords;
		this.audit = audit;
	}

	@Transactional(isolation = Isolation.READ_COMMITTED, timeoutString = "${app.ingest.transaction-timeout-seconds}")
	public void rebuild(String tenantId, UUID runId, Set<String> memberIds) {
		if (memberIds.isEmpty()) {
			return;
		}
		lock.lockMembers(tenantId, memberIds); // already held during an ingest, then this does nothing

		// Lock the old and the new person key: a changed phone number affects both groups of people.
		Set<PersonKey> keys = new HashSet<>();
		goldenRecords.findIdentities(tenantId, memberIds).stream().map(MemberIdentity::personKey)
				.filter(Objects::nonNull).forEach(keys::add);
		loadMembers(tenantId, memberIds).forEach(member -> personKeys.create(member).ifPresent(keys::add));
		lock.lockPersons(tenantId, keys);

		// Read again in new statements. While we waited for the lock, another page may have saved the same person.
		List<MemberIdentity> before = new ArrayList<>(goldenRecords.findIdentitiesByPerson(tenantId, keys));
		Set<String> affected = new TreeSet<>(memberIds);
		before.forEach(identity -> affected.add(identity.memberId()));
		before = goldenRecords.findIdentities(tenantId, affected);

		List<MemberHistory> members = loadMembers(tenantId, affected);
		if (members.isEmpty()) {
			return; // only claims so far; they are applied when the member arrives
		}
		Map<String, List<ClaimRecord>> claims = loadClaims(tenantId, affected);

		Map<String, PersonKey> keyByMember = new HashMap<>();
		members.forEach(member -> personKeys.create(member).ifPresent(key -> keyByMember.put(member.memberId(), key)));
		List<PersonGroup> people = groupPeople(members, keyByMember);

		List<GoldenRecord> records = new ArrayList<>();
		List<MemberIdentity> identities = new ArrayList<>();
		for (PersonGroup person : people) {
			GoldenRecord record = factory.build(person, claimsOf(person, claims));
			records.add(record);
			record.memberIds().forEach(id -> identities.add(new MemberIdentity(id, record.primaryMemberId(), keyByMember.get(id))));
		}
		Set<String> previousPrimaryIds = before.stream().map(MemberIdentity::primaryMemberId).collect(Collectors.toSet());
		goldenRecords.replace(tenantId, records, identities, previousPrimaryIds);
		writeAudit(tenantId, runId, before, people);
	}

	private List<PersonGroup> groupPeople(List<MemberHistory> members, Map<String, PersonKey> keyByMember) {
		List<PersonGroup> people = new ArrayList<>();
		Map<PersonKey, List<MemberHistory>> candidates = new HashMap<>();
		for (MemberHistory member : members) {
			PersonKey key = keyByMember.get(member.memberId());
			if (key == null) {
				people.add(new PersonGroup(List.of(member), List.of()));
			}
			else {
				candidates.computeIfAbsent(key, unused -> new ArrayList<>()).add(member);
			}
		}
		candidates.values().forEach(sameKey -> people.addAll(grouper.group(sameKey)));
		return people;
	}

	private void writeAudit(String tenantId, UUID runId, List<MemberIdentity> before, List<PersonGroup> people) {
		Set<Set<String>> now = people.stream().map(PersonGroup::memberIds).collect(Collectors.toSet());
		before.stream()
				.collect(Collectors.groupingBy(MemberIdentity::primaryMemberId,
						Collectors.mapping(MemberIdentity::memberId, Collectors.toCollection(TreeSet::new))))
				.values().stream()
				.filter(group -> group.size() > 1 && now.stream().noneMatch(current -> current.containsAll(group)))
				.forEach(group -> audit.saveIfChanged(tenantId, runId, group, MergeDecision.SPLIT, "NO_LONGER_MATCHES"));

		Set<Set<String>> reviewed = new HashSet<>();
		for (PersonGroup person : people) {
			if (person.members().size() > 1) {
				audit.saveIfChanged(tenantId, runId, person.memberIds(), MergeDecision.MERGED, "PERSON_KEY_NAME_AND_SAME_CALL");
			}
			if (!person.possibleDuplicates().isEmpty()) {
				Set<String> together = new TreeSet<>(person.memberIds());
				together.addAll(person.possibleDuplicateIds());
				if (reviewed.add(together)) {
					audit.saveIfChanged(tenantId, runId, together, MergeDecision.REVIEW, "PERSON_KEY_AND_NAME_ONLY");
				}
			}
		}
	}

	private List<MemberHistory> loadMembers(String tenantId, Set<String> memberIds) {
		return sourceRecords.findByMembers(tenantId, SourceType.MEMBERS, memberIds).stream()
				.map(row -> new MemberVersion(read(mappers.members(row.schemaVersion()), row), row.snapshotDate(), row.contentHash()))
				.collect(Collectors.groupingBy(version -> version.member().memberId()))
				.entrySet().stream().map(entry -> new MemberHistory(entry.getKey(), entry.getValue())).toList();
	}

	private Map<String, List<ClaimRecord>> loadClaims(String tenantId, Set<String> memberIds) {
		return sourceRecords.findByMembers(tenantId, SourceType.CLAIMS, memberIds).stream()
				.map(row -> read(mappers.claims(row.schemaVersion()), row))
				.collect(Collectors.groupingBy(ClaimRecord::memberId));
	}

	private static List<ClaimRecord> claimsOf(PersonGroup person, Map<String, List<ClaimRecord>> claims) {
		return person.memberIds().stream().map(id -> claims.getOrDefault(id, List.of())).flatMap(Collection::stream).toList();
	}

	private static <T> T read(RecordMapper<T> mapper, SourceRecord row) {
		if (mapper.map(row.raw()) instanceof MappingResult.Valid<T> valid) {
			return valid.value();
		}
		throw new IllegalStateException("A saved row no longer maps with " + mapper.version());
	}
}
