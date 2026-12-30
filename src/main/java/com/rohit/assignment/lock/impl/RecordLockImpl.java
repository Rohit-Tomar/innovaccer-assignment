package com.rohit.assignment.lock.impl;

import java.nio.ByteBuffer;
import java.util.Collection;
import java.util.Set;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.lock.RecordLock;
import com.rohit.assignment.model.PersonKey;
import com.rohit.assignment.util.HashUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Locks single members and persons inside Postgres. All app instances share the database, so this works across
 * servers without extra infrastructure, and a crash releases the locks.
 */
@Component
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class RecordLockImpl implements RecordLock {

	private static final String MEMBER = "M";
	private static final String PERSON = "P";

	private final JdbcTemplate jdbc;
	private final AppProperties properties;

	@Override
	public void lockMembers(String tenantId, Set<String> memberIds) {
		lockAll(MEMBER, tenantId, memberIds);
	}

	@Override
	public void lockPersons(String tenantId, Set<PersonKey> keys) {
		lockAll(PERSON, tenantId, keys.stream().map(PersonKey::digest).toList());
	}

	private void lockAll(String type, String tenantId, Collection<String> values) {
		Long[] lockNumbers = sortedLockNumbers(type, tenantId, values);
		if (lockNumbers.length == 0) {
			return;
		}
		limitWaitingTime();
		takeLocks(lockNumbers);
	}

	// Sorted, so two pages with the same people in a different order cannot wait for each other in a circle.
	private static Long[] sortedLockNumbers(String type, String tenantId, Collection<String> values) {
		return values.stream()
				.map(value -> lockNumber(type, tenantId, value))
				.distinct()
				.sorted()
				.toArray(Long[]::new);
	}

	/** Postgres locks a number, so we use the first 8 bytes of a hash. The type keeps members and persons apart. */
	private static long lockNumber(String type, String tenantId, String value) {
		return ByteBuffer.wrap(HashUtils.sha256(type + "\n" + tenantId + "\n" + value)).getLong();
	}

	/** Applies to the current transaction only. */
	private void limitWaitingTime() {
		String timeout = properties.ingest().lockTimeout().toMillis() + "ms";
		jdbc.queryForObject("SELECT set_config('lock_timeout', ?, true)", String.class, timeout);
	}

	private void takeLocks(Long[] lockNumbers) {
		jdbc.query(connection -> {
			var statement = connection.prepareStatement("SELECT pg_advisory_xact_lock(k) FROM unnest(?) AS k");
			statement.setArray(1, connection.createArrayOf("bigint", lockNumbers));
			return statement;
		}, row -> {
			// The locks are the effect we want; there is no result to read.
		});
	}
}
