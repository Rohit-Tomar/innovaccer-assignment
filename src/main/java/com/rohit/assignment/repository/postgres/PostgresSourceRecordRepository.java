package com.rohit.assignment.repository.postgres;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import com.rohit.assignment.model.SaveResult;
import com.rohit.assignment.model.SourceRecord;
import com.rohit.assignment.model.SourceType;
import com.rohit.assignment.repository.SourceRecordRepository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.json.JsonMapper;

@Repository
public class PostgresSourceRecordRepository implements SourceRecordRepository {

	/*
	 * A known row is touched only when it comes back in a later snapshot. Example: X, then Y, then X again. The
	 * third row has the same hash as the first, but it is now the newest truth, so its date must move forward.
	 * Claims have no snapshot date, and NULL > NULL is never true, so a repeated claim changes nothing.
	 * "xmax = 0" is true only for a freshly inserted row.
	 */
	private static final String SAVE = """
			INSERT INTO source_record AS saved (tenant_id, source, member_id, content_hash, raw, schema_version, snapshot_date)
			SELECT ?, ?, row.member_id, row.content_hash, row.raw::json, ?, ?
			FROM unnest(?::text[], ?::text[], ?::text[]) AS row (member_id, content_hash, raw)
			ON CONFLICT (tenant_id, source, member_id, content_hash) DO UPDATE
			SET snapshot_date = excluded.snapshot_date
			WHERE excluded.snapshot_date > saved.snapshot_date
			RETURNING saved.member_id, (saved.xmax = 0) AS inserted
			""";

	private static final String FIND = """
			SELECT member_id, content_hash, raw, schema_version, snapshot_date
			FROM source_record WHERE tenant_id = ? AND source = ? AND member_id = ANY (?)
			""";

	private final JdbcTemplate jdbc;
	private final JsonMapper json;

	public PostgresSourceRecordRepository(JdbcTemplate jdbc, JsonMapper json) {
		this.jdbc = jdbc;
		this.json = json;
	}

	@Override
	public SaveResult saveAll(String tenantId, List<SourceRecord> rows) {
		if (rows.isEmpty()) {
			return new SaveResult(0, 0, Set.of());
		}
		SourceRecord first = rows.get(0); // source, version and snapshot are the same for the whole page
		Set<String> changed = new HashSet<>();
		int[] counts = new int[2];
		jdbc.query(connection -> {
			var statement = connection.prepareStatement(SAVE);
			statement.setString(1, tenantId);
			statement.setString(2, first.source().name());
			statement.setString(3, first.schemaVersion());
			statement.setObject(4, first.snapshotDate(), java.sql.Types.DATE);
			statement.setArray(5, connection.createArrayOf("text", column(rows, SourceRecord::memberId)));
			statement.setArray(6, connection.createArrayOf("text", column(rows, SourceRecord::contentHash)));
			statement.setArray(7, connection.createArrayOf("text", column(rows, row -> json.writeValueAsString(row.raw()))));
			return statement;
		}, row -> {
			changed.add(row.getString("member_id"));
			counts[row.getBoolean("inserted") ? 0 : 1]++;
		});
		return new SaveResult(counts[0], counts[1], changed);
	}

	@Override
	public List<SourceRecord> findByMembers(String tenantId, SourceType source, Set<String> memberIds) {
		if (memberIds.isEmpty()) {
			return List.of();
		}
		return jdbc.query(connection -> {
			var statement = connection.prepareStatement(FIND);
			statement.setString(1, tenantId);
			statement.setString(2, source.name());
			statement.setArray(3, connection.createArrayOf("text", memberIds.toArray()));
			return statement;
		}, (row, number) -> new SourceRecord(source, row.getString("member_id"), row.getString("content_hash"),
				json.readTree(row.getString("raw")), row.getString("schema_version"),
				row.getObject("snapshot_date", LocalDate.class)));
	}

	private static Object[] column(List<SourceRecord> rows, Function<SourceRecord, String> field) {
		return rows.stream().map(field).toArray();
	}
}
