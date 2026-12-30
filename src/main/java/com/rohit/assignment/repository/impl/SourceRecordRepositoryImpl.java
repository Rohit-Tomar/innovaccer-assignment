package com.rohit.assignment.repository.impl;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.model.SaveResult;
import com.rohit.assignment.model.SourceRecord;
import com.rohit.assignment.repository.SourceRecordRepository;
import com.rohit.assignment.util.JdbcUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;

import tools.jackson.databind.json.JsonMapper;

@Repository
@RequiredArgsConstructor
public class SourceRecordRepositoryImpl implements SourceRecordRepository {

	/*
	 * A known row is touched only when it comes back in a later snapshot. Example: X, then Y, then X again. The
	 * third row has the same hash as the first, but it is now the newest truth, so its date must move forward.
	 * Claims have no snapshot date, and NULL > NULL is never true, so a repeated claim changes nothing.
	 * "xmax = 0" is true only for a freshly inserted row.
	 */
	private static final String SAVE = """
			INSERT INTO source_record AS saved (tenant_id, source, member_id, content_hash, raw, schema_version, snapshot_date)
			SELECT :tenantId, :source, row.member_id, row.content_hash, row.raw::json, :schemaVersion, row.snapshot_date::date
			FROM unnest(:memberIds::text[], :hashes::text[], :rawRows::text[], :snapshotDates::text[])
				AS row (member_id, content_hash, raw, snapshot_date)
			ON CONFLICT (tenant_id, source, member_id, content_hash) DO UPDATE
			SET snapshot_date = excluded.snapshot_date
			WHERE excluded.snapshot_date > saved.snapshot_date
			RETURNING saved.member_id, (saved.xmax = 0) AS inserted
			""";

	private static final String FIND = """
			SELECT member_id, content_hash, raw, schema_version, snapshot_date
			FROM source_record WHERE tenant_id = :tenantId AND source = :source AND member_id = ANY (:memberIds)
			""";

	private final NamedParameterJdbcTemplate jdbc;
	private final JsonMapper json;

	@Override
	public SaveResult saveAll(String tenantId, List<SourceRecord> rows) {
		if (rows.isEmpty()) {
			return new SaveResult(0, 0, Set.of());
		}
		List<SavedRow> saved = jdbc.query(SAVE, saveParameters(tenantId, rows),
				(row, number) -> new SavedRow(row.getString("member_id"), row.getBoolean("inserted")));
		return toSaveResult(saved);
	}

	@Override
	public List<SourceRecord> findByMembers(String tenantId, SourceType source, Set<String> memberIds) {
		if (memberIds.isEmpty()) {
			return List.of();
		}
		Map<String, Object> parameters = Map.of("tenantId", tenantId, "source", source.name(),
				"memberIds", JdbcUtils.textArray(memberIds));
		return jdbc.query(FIND, parameters, (row, number) -> toSourceRecord(source, row));
	}

	/** One array per column sends the whole page in a single statement. */
	private SqlParameterSource saveParameters(String tenantId, List<SourceRecord> rows) {
		SourceRecord first = rows.get(0); // source and version are the same for the whole page
		return new MapSqlParameterSource()
				.addValue("tenantId", tenantId)
				.addValue("source", first.source().name())
				.addValue("schemaVersion", first.schemaVersion())
				.addValue("memberIds", column(rows, SourceRecord::memberId))
				.addValue("hashes", column(rows, SourceRecord::contentHash))
				.addValue("rawRows", column(rows, row -> json.writeValueAsString(row.raw())))
				.addValue("snapshotDates", column(rows, row -> Objects.toString(row.snapshotDate(), null))); // v2 has one per row
	}

	private static SqlArrayValue column(List<SourceRecord> rows, Function<SourceRecord, String> field) {
		return JdbcUtils.textArray(rows.stream().map(field).toList());
	}

	private static SaveResult toSaveResult(List<SavedRow> saved) {
		int inserted = (int) saved.stream().filter(SavedRow::inserted).count();
		Set<String> changed = saved.stream().map(SavedRow::memberId).collect(Collectors.toSet());
		return new SaveResult(inserted, saved.size() - inserted, changed);
	}

	private SourceRecord toSourceRecord(SourceType source, ResultSet row) throws SQLException {
		return new SourceRecord(source, row.getString("member_id"), row.getString("content_hash"),
				json.readTree(row.getString("raw")), row.getString("schema_version"),
				row.getObject("snapshot_date", LocalDate.class));
	}

	/** A row the database really wrote: inserted, or refreshed by a later snapshot. */
	private record SavedRow(String memberId, boolean inserted) {
	}
}
