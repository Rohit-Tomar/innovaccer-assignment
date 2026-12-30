package com.rohit.assignment.repository.postgres;

import java.util.LinkedHashMap;
import java.util.Map;

import com.rohit.assignment.dto.response.StatusResponse;
import com.rohit.assignment.repository.StatusRepository;

import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PostgresStatusRepository implements StatusRepository {

	private static final String COUNTS = """
			SELECT coalesce(sum(cardinality(member_ids)), 0) AS source_member_ids,
				count(*) AS golden_records,
				count(*) FILTER (WHERE cardinality(member_ids) > 1) AS merged_people,
				count(*) FILTER (WHERE 'POSSIBLE_DUPLICATE' = ANY (data_flags)) AS possible_duplicates,
				count(*) FILTER (WHERE NOT do_not_contact AND cardinality(open_gaps) > 0) AS on_worklist,
				count(*) FILTER (WHERE do_not_contact) AS do_not_contact,
				count(*) FILTER (WHERE opted_out) AS opted_out,
				count(*) FILTER (WHERE deceased) AS deceased,
				coalesce(sum(cardinality(open_gaps)), 0) AS open_gaps,
				coalesce(sum(cardinality(closed_gaps)), 0) AS gaps_closed_by_claims,
				(SELECT count(*) FROM source_record c WHERE c.tenant_id = ? AND c.source = 'CLAIMS' AND NOT EXISTS
					(SELECT 1 FROM member_identity i WHERE i.tenant_id = c.tenant_id AND i.member_id = c.member_id)) AS claims_waiting,
				(SELECT count(*) FROM dead_letter WHERE tenant_id = ?) AS dead_letters,
				(SELECT count(*) FROM ingest_run WHERE tenant_id = ? AND status = 'FAILED') AS failed_ingests
			FROM golden_record WHERE tenant_id = ?
			""";

	private final JdbcTemplate jdbc;

	public PostgresStatusRepository(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public StatusResponse.Counts counts(String tenantId) {
		return jdbc.queryForObject(COUNTS, new DataClassRowMapper<>(StatusResponse.Counts.class), tenantId, tenantId,
				tenantId, tenantId);
	}

	@Override
	public Map<String, Long> dataFlags(String tenantId) {
		Map<String, Long> flags = new LinkedHashMap<>();
		jdbc.query("SELECT flag, count(*) AS members FROM golden_record, unnest(data_flags) AS flag "
				+ "WHERE tenant_id = ? GROUP BY flag ORDER BY flag",
				row -> {
					flags.put(row.getString("flag"), row.getLong("members"));
				}, tenantId);
		return flags;
	}
}
