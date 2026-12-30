package com.rohit.assignment.repository.postgres;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.rohit.assignment.mapper.row.GoldenRecordRowMapper;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MemberIdentity;
import com.rohit.assignment.model.PersonKey;
import com.rohit.assignment.repository.GoldenRecordRepository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PostgresGoldenRecordRepository implements GoldenRecordRepository {

	private static final int BATCH_SIZE = 500;

	private static final String UPSERT_GOLDEN = """
			INSERT INTO golden_record (tenant_id, primary_member_id, member_ids, first_name, last_name, sex, birth_year,
				preferred_language, phone, care_manager, risk_score, open_gaps, closed_gaps, unknown_gaps, last_contact_at,
				last_contact_outcome, opted_out, deceased, deceased_date, do_not_contact, do_not_contact_reasons,
				data_flags, snapshot_date)
			VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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
			INSERT INTO member_identity (tenant_id, member_id, primary_member_id, person_key) VALUES (?, ?, ?, ?)
			ON CONFLICT (tenant_id, member_id) DO UPDATE
			SET primary_member_id = excluded.primary_member_id, person_key = excluded.person_key
			""";

	private static final String DELETE_ORPHANS = """
			DELETE FROM golden_record g WHERE g.tenant_id = ? AND g.primary_member_id = ANY (?)
			AND NOT EXISTS (SELECT 1 FROM member_identity i
				WHERE i.tenant_id = g.tenant_id AND i.primary_member_id = g.primary_member_id)
			""";

	private final JdbcTemplate jdbc;
	private final GoldenRecordRowMapper rowMapper;

	public PostgresGoldenRecordRepository(JdbcTemplate jdbc, GoldenRecordRowMapper rowMapper) {
		this.jdbc = jdbc;
		this.rowMapper = rowMapper;
	}

	@Override
	public List<MemberIdentity> findIdentities(String tenantId, Set<String> memberIds) {
		return findIdentities(tenantId, "member_id", memberIds.toArray());
	}

	@Override
	public List<MemberIdentity> findIdentitiesByPerson(String tenantId, Set<PersonKey> keys) {
		return findIdentities(tenantId, "person_key", keys.stream().map(PersonKey::digest).toArray());
	}

	// column is always one of the two constants above, never caller input.
	private List<MemberIdentity> findIdentities(String tenantId, String column, Object[] values) {
		if (values.length == 0) {
			return List.of();
		}
		return jdbc.query(connection -> {
			PreparedStatement statement = connection.prepareStatement("SELECT member_id, primary_member_id, person_key "
					+ "FROM member_identity WHERE tenant_id = ? AND " + column + " = ANY (?)");
			statement.setString(1, tenantId);
			statement.setArray(2, connection.createArrayOf("text", values));
			return statement;
		}, (row, number) -> {
			String key = row.getString("person_key");
			return new MemberIdentity(row.getString("member_id"), row.getString("primary_member_id"),
					key == null ? null : new PersonKey(key));
		});
	}

	/** The order matters: member_identity points to golden_record, so the new target must exist before the old one goes. */
	@Override
	public void replace(String tenantId, Collection<GoldenRecord> records, Collection<MemberIdentity> identities,
			Set<String> previousPrimaryIds) {
		jdbc.batchUpdate(UPSERT_GOLDEN, records, BATCH_SIZE, (statement, record) -> bind(statement, tenantId, record));
		jdbc.batchUpdate(UPSERT_IDENTITY, identities, BATCH_SIZE, (statement, identity) -> {
			statement.setString(1, tenantId);
			statement.setString(2, identity.memberId());
			statement.setString(3, identity.primaryMemberId());
			statement.setString(4, identity.personKey() == null ? null : identity.personKey().digest());
		});
		jdbc.update(DELETE_ORPHANS, statement -> {
			statement.setString(1, tenantId);
			statement.setArray(2, statement.getConnection().createArrayOf("text", previousPrimaryIds.toArray()));
		});
	}

	/** One joined query: two separate reads could miss a member while a merge commits between them. */
	@Override
	public Optional<GoldenRecord> findByAnyMemberId(String tenantId, String memberId) {
		return jdbc.query("""
				SELECT g.* FROM member_identity i
				JOIN golden_record g ON g.tenant_id = i.tenant_id AND g.primary_member_id = i.primary_member_id
				WHERE i.tenant_id = ? AND i.member_id = ?
				""", rowMapper, tenantId, memberId).stream().findFirst();
	}

	private static void bind(PreparedStatement statement, String tenantId, GoldenRecord record) throws SQLException {
		int i = 1;
		statement.setString(i++, tenantId);
		statement.setString(i++, record.primaryMemberId());
		statement.setArray(i++, array(statement, record.memberIds()));
		statement.setString(i++, record.firstName());
		statement.setString(i++, record.lastName());
		statement.setString(i++, record.sex());
		statement.setObject(i++, record.birthYear(), Types.INTEGER);
		statement.setString(i++, record.preferredLanguage());
		statement.setString(i++, record.phone());
		statement.setString(i++, record.careManager());
		statement.setBigDecimal(i++, record.riskScore());
		statement.setArray(i++, array(statement, record.openGaps()));
		statement.setArray(i++, array(statement, record.closedGaps()));
		statement.setArray(i++, array(statement, record.unknownGaps()));
		statement.setObject(i++, record.lastContactAt() == null ? null : record.lastContactAt().atOffset(ZoneOffset.UTC),
				Types.TIMESTAMP_WITH_TIMEZONE);
		statement.setString(i++, record.lastContactOutcome());
		statement.setBoolean(i++, record.optedOut());
		statement.setBoolean(i++, record.deceased());
		statement.setObject(i++, record.deceasedDate(), Types.DATE);
		statement.setBoolean(i++, record.doNotContact());
		statement.setArray(i++, array(statement, record.doNotContactReasons()));
		statement.setArray(i++, array(statement, record.dataFlags()));
		statement.setObject(i, record.snapshotDate(), Types.DATE);
	}

	private static java.sql.Array array(PreparedStatement statement, Collection<?> values) throws SQLException {
		Connection connection = statement.getConnection();
		return connection.createArrayOf("text", values.stream().map(Object::toString).sorted().toArray());
	}
}
