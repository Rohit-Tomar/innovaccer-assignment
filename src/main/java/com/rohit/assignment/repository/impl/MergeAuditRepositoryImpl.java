package com.rohit.assignment.repository.impl;

import java.util.Collection;
import java.util.UUID;

import com.rohit.assignment.enums.MergeDecision;
import com.rohit.assignment.enums.MergeReason;
import com.rohit.assignment.repository.MergeAuditRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MergeAuditRepositoryImpl implements MergeAuditRepository {

	private static final String SAVE = """
			INSERT INTO merge_audit (tenant_id, run_id, member_ids, decision, rule)
			SELECT ?, ?, ?, ?, ?
			WHERE ? IS DISTINCT FROM (SELECT decision FROM merge_audit WHERE tenant_id = ? AND member_ids = ?
				ORDER BY id DESC LIMIT 1)
			""";

	private final JdbcTemplate jdbc;

	@Override
	public void saveIfChanged(String tenantId, UUID runId, Collection<String> memberIds, MergeDecision decision,
			MergeReason reason) {
		jdbc.update(SAVE, statement -> {
			var ids = statement.getConnection().createArrayOf("text", memberIds.stream().sorted().toArray());
			statement.setString(1, tenantId);
			statement.setObject(2, runId);
			statement.setArray(3, ids);
			statement.setString(4, decision.name());
			statement.setString(5, reason.name());
			statement.setString(6, decision.name());
			statement.setString(7, tenantId);
			statement.setArray(8, ids);
		});
	}
}
