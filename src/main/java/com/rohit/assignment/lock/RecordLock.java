package com.rohit.assignment.lock;

import java.util.Set;

import com.rohit.assignment.model.PersonKey;

/** Fine-grained locks shared by every app instance. They are released when the transaction ends. */
public interface RecordLock {

	void lockMembers(String tenantId, Set<String> memberIds);

	/** Call only after lockMembers. Everyone taking locks in the same order is what prevents deadlocks. */
	void lockPersons(String tenantId, Set<PersonKey> keys);
}
