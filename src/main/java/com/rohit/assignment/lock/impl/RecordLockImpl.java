package com.rohit.assignment.lock.impl;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.Set;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.lock.RecordLock;
import com.rohit.assignment.model.PersonKey;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Locks single members and persons inside Postgres. All app instances share the database, so this works across
 * servers without extra infrastructure, and a crash releases the locks.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class RecordLockImpl implements RecordLock {

	private final JdbcTemplate jdbc;
	private final String lockTimeout;

	public RecordLockImpl(JdbcTemplate jdbc, AppProperties properties) {
		this.jdbc = jdbc;
		this.lockTimeout = properties.ingest().lockTimeout().toMillis() + "ms";
	}

	@Override
	public void lockMembers(String tenantId, Set<String> memberIds) {
		lock('M', tenantId, memberIds);
	}

	@Override
	public void lockPersons(String tenantId, Set<PersonKey> keys) {
		lock('P', tenantId, keys.stream().map(PersonKey::digest).toList());
	}

	private void lock(char type, String tenantId, Collection<String> values) {
		// Sorted, so two pages with the same people in a different order cannot wait for each other in a circle.
		Long[] keys = values.stream().map(value -> hash(type, tenantId, value)).distinct().sorted().toArray(Long[]::new);
		if (keys.length == 0) {
			return;
		}
		jdbc.queryForObject("SELECT set_config('lock_timeout', ?, true)", String.class, lockTimeout);
		jdbc.query(connection -> {
			var statement = connection.prepareStatement("SELECT pg_advisory_xact_lock(k) FROM unnest(?) AS k");
			statement.setArray(1, connection.createArrayOf("bigint", keys));
			return statement;
		}, row -> {
		});
	}

	// The type is part of the key, so a member lock and a person lock do not share a number.
	private static long hash(char type, String tenantId, String value) {
		try {
			byte[] text = (type + "\n" + tenantId + "\n" + value).getBytes(StandardCharsets.UTF_8);
			return ByteBuffer.wrap(MessageDigest.getInstance("SHA-256").digest(text)).getLong();
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
