package com.rohit.assignment.repository.impl;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.mapper.row.GoldenRecordRowMapper;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberIdentity;
import com.rohit.assignment.model.PersonKey;
import com.rohit.assignment.repository.GoldenRecordRepository;
import com.rohit.assignment.util.JdbcUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class GoldenRecordRepositoryImpl implements GoldenRecordRepository {

	private static final String UPSERT_GOLDEN = """
			INSERT INTO golden_record (tenant_id, primary_member_id, member_ids, first_name, last_name, sex, birth_year,
				preferred_language, phone, care_manager, risk_score, open_gaps, closed_gaps, unknown_gaps, last_contact_at,
				last_contact_outcome, opted_out, deceased, deceased_date, do_not_contact, do_not_contact_reasons,
				data_flags, snapshot_date)
			VALUES (:tenantId, :primaryMemberId, :memberIds, :firstName, :lastName, :sex, :birthYear,
				:preferredLanguage, :phone, :careManager, :riskScore, :openGaps, :closedGaps, :unknownGaps, :lastContactAt,
				:lastContactOutcome, :optedOut, :deceased, :deceasedDate, :doNotContact, :doNotContactReasons,
				:dataFlags, :snapshotDate)
			ON CONFLICT (tenant_id, primary_member_id) DO UPDATE SET
				member_ids = excluded.member_ids, first_name = excluded.first_name, last_name = excluded.last_name,
				sex = excluded.sex, birth_year = excluded.birth_year, preferred_language = excluded.preferred_language,
				phone = excluded.phone, care_manager = excluded.care_manager, risk_score = excluded.risk_score,
				open_gaps = excluded.open_gaps, closed_gaps = excluded.closed_gaps, unknown_gaps = excluded.unknown_gaps,
				last_contact_at = excluded.last_contact_at, last_contact_outcome = excluded.last_contact_outcome,
				opted_out = excluded.opted_out, deceased = excluded.deceased, deceased_date = excluded.deceased_date,
				do_not_contact = excluded.do_not_contact, do_not_contact_reasons = excluded.do_not_contact_reasons,
				data_flags = excluded.data_flags, snapshot_date = excluded.snapshot_date, updated_at = now()
			""";

	private static final String UPSERT_IDENTITY = """
			INSERT INTO member_identity (tenant_id, member_id, primary_member_id, person_key)
			VALUES (:tenantId, :memberId, :primaryMemberId, :personKey)
			ON CONFLICT (tenant_id, member_id) DO UPDATE
			SET primary_member_id = excluded.primary_member_id, person_key = excluded.person_key
			""";

	private static final String DELETE_ORPHANS = """
			DELETE FROM golden_record g WHERE g.tenant_id = :tenantId AND g.primary_member_id = ANY (:primaryIds)
			AND NOT EXISTS (SELECT 1 FROM member_identity i
				WHERE i.tenant_id = g.tenant_id AND i.primary_member_id = g.primary_member_id)
			""";

	private static final String FIND_IDENTITIES = """
			SELECT member_id, primary_member_id, person_key FROM member_identity
			WHERE tenant_id = :tenantId AND %s = ANY (:values)
			""";

	/** One joined query: two separate reads could miss a member while a merge commits between them. */
	private static final String FIND_BY_ANY_MEMBER_ID = """
			SELECT g.* FROM member_identity i
			JOIN golden_record g ON g.tenant_id = i.tenant_id AND g.primary_member_id = i.primary_member_id
			WHERE i.tenant_id = :tenantId AND i.member_id = :memberId
			""";

	private final NamedParameterJdbcTemplate jdbc;
	private final GoldenRecordRowMapper rowMapper;
	private final AppProperties properties;

	@Override
	public List<MemberIdentity> findIdentities(String tenantId, Set<String> memberIds) {
		return findIdentities(tenantId, "member_id", memberIds);
	}

	@Override
	public List<MemberIdentity> findIdentitiesByPerson(String tenantId, Set<PersonKey> keys) {
		return findIdentities(tenantId, "person_key", keys.stream().map(PersonKey::digest).toList());
	}

	@Override
	public Optional<GoldenRecord> findByAnyMemberId(String tenantId, String memberId) {
		return jdbc.query(FIND_BY_ANY_MEMBER_ID, Map.of("tenantId", tenantId, "memberId", memberId), rowMapper)
				.stream().findFirst();
	}

	/** The order matters: member_identity points to golden_record, so the new target must exist before the old one goes. */
	@Override
	public void replace(String tenantId, Collection<GoldenRecord> records, Collection<MemberIdentity> identities,
			Set<String> previousPrimaryIds) {
		updateInBatches(UPSERT_GOLDEN, records.stream().map(record -> goldenParameters(tenantId, record)).toList());
		updateInBatches(UPSERT_IDENTITY, identities.stream().map(identity -> identityParameters(tenantId, identity)).toList());
		jdbc.update(DELETE_ORPHANS, Map.of("tenantId", tenantId, "primaryIds", JdbcUtils.textArray(previousPrimaryIds)));
	}

	// column is always one of the two constants above, never caller input.
	private List<MemberIdentity> findIdentities(String tenantId, String column, Collection<String> values) {
		if (values.isEmpty()) {
			return List.of();
		}
		return jdbc.query(FIND_IDENTITIES.formatted(column),
				Map.of("tenantId", tenantId, "values", JdbcUtils.textArray(values)),
				(row, number) -> toIdentity(row));
	}

	private static MemberIdentity toIdentity(ResultSet row) throws SQLException {
		PersonKey key = Optional.ofNullable(row.getString("person_key")).map(PersonKey::new).orElse(null);
		return new MemberIdentity(row.getString("member_id"), row.getString("primary_member_id"), key);
	}

	private void updateInBatches(String sql, List<SqlParameterSource> rows) {
		int batchSize = properties.ingest().batchSize();
		for (int start = 0; start < rows.size(); start += batchSize) {
			int end = Math.min(start + batchSize, rows.size());
			jdbc.batchUpdate(sql, rows.subList(start, end).toArray(SqlParameterSource[]::new));
		}
	}

	// Nullable values name their SQL type, so the types stay the same for every row of a batch, null or not.
	private static SqlParameterSource goldenParameters(String tenantId, GoldenRecord record) {
		return new MapSqlParameterSource()
				.addValue("tenantId", tenantId)
				.addValue("primaryMemberId", record.primaryMemberId())
				.addValue("memberIds", sortedArray(record.memberIds()))
				.addValue("firstName", record.firstName(), Types.VARCHAR)
				.addValue("lastName", record.lastName(), Types.VARCHAR)
				.addValue("sex", record.sex(), Types.VARCHAR)
				.addValue("birthYear", record.birthYear(), Types.INTEGER)
				.addValue("preferredLanguage", record.preferredLanguage(), Types.VARCHAR)
				.addValue("phone", record.phone(), Types.VARCHAR)
				.addValue("careManager", record.careManager(), Types.VARCHAR)
				.addValue("riskScore", record.riskScore(), Types.NUMERIC)
				.addValue("openGaps", sortedArray(record.openGaps()))
				.addValue("closedGaps", sortedArray(record.closedGaps()))
				.addValue("unknownGaps", sortedArray(record.unknownGaps()))
				.addValue("lastContactAt", JdbcUtils.toUtc(record.lastContactAt()), Types.TIMESTAMP_WITH_TIMEZONE)
				.addValue("lastContactOutcome", record.lastContactOutcome(), Types.VARCHAR)
				.addValue("optedOut", record.optedOut())
				.addValue("deceased", record.deceased())
				.addValue("deceasedDate", record.deceasedDate(), Types.DATE)
				.addValue("doNotContact", record.doNotContact())
				.addValue("doNotContactReasons", sortedArray(record.doNotContactReasons()))
				.addValue("dataFlags", sortedArray(record.dataFlags()))
				.addValue("snapshotDate", record.snapshotDate(), Types.DATE);
	}

	private static SqlParameterSource identityParameters(String tenantId, MemberIdentity identity) {
		String personKey = Optional.ofNullable(identity.personKey()).map(PersonKey::digest).orElse(null);
		return new MapSqlParameterSource()
				.addValue("tenantId", tenantId)
				.addValue("memberId", identity.memberId())
				.addValue("primaryMemberId", identity.primaryMemberId())
				.addValue("personKey", personKey, Types.VARCHAR);
	}

	/** Sorted, so the same person is always stored in the same way. */
	private static SqlArrayValue sortedArray(Collection<?> values) {
		return JdbcUtils.textArray(values.stream().map(Object::toString).sorted().toList());
	}
}
