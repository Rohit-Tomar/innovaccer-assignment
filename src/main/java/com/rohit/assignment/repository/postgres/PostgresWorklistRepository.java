package com.rohit.assignment.repository.postgres;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.mapper.row.GoldenRecordRowMapper;
import com.rohit.assignment.model.WorklistEntry;
import com.rohit.assignment.model.WorklistFilter;
import com.rohit.assignment.model.WorklistPage;
import com.rohit.assignment.repository.WorklistRepository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Priority agreed at kickoff: risk score x open gaps + full weeks since the last contact. This SQL is the only place
 * the formula exists. A contact in the future counts as 0 weeks.
 */
@Repository
public class PostgresWorklistRepository implements WorklistRepository {

	private static final String CALLABLE = """
			FROM golden_record
			WHERE tenant_id = ? AND NOT do_not_contact AND cardinality(open_gaps) > 0
			""";

	private static final String RANKED = """
			SELECT scored.*, risk * cardinality(open_gaps) + weeks AS priority
			FROM (SELECT *, coalesce(risk_score, ?) AS risk,
					CASE WHEN last_contact_at IS NULL THEN ?
						ELSE least(?, greatest(0, floor(extract(epoch FROM (?::timestamptz - last_contact_at)) / 604800)))
					END::integer AS weeks
				%s) scored
			ORDER BY priority DESC, risk DESC, primary_member_id
			LIMIT ? OFFSET ?
			""";

	private final JdbcTemplate jdbc;
	private final GoldenRecordRowMapper members;
	private final AppProperties.Priority settings;

	public PostgresWorklistRepository(JdbcTemplate jdbc, GoldenRecordRowMapper members, AppProperties properties) {
		this.jdbc = jdbc;
		this.members = members;
		this.settings = properties.priority();
	}

	@Override
	public WorklistPage findRanked(String tenantId, WorklistFilter filter, Instant now) {
		StringBuilder where = new StringBuilder(CALLABLE);
		List<Object> filters = new ArrayList<>(List.of(tenantId));
		addFilter(where, filters, " AND care_manager = ?", filter.careManager());
		addFilter(where, filters, " AND ? = ANY (open_gaps)", filter.measure());
		addFilter(where, filters, " AND preferred_language = ?", filter.language());

		long total = jdbc.queryForObject("SELECT count(*) " + where, Long.class, filters.toArray());
		List<Object> values = new ArrayList<>(List.of(settings.missingRiskScore(), settings.neverContactedWeeks(),
				settings.maxWeeks(), now.atOffset(ZoneOffset.UTC)));
		values.addAll(filters);
		values.add(filter.size());
		values.add((long) filter.page() * filter.size());
		List<WorklistEntry> entries = jdbc.query(RANKED.formatted(where), (row, number) -> new WorklistEntry(
				members.mapRow(row, number), row.getBigDecimal("priority").stripTrailingZeros(), row.getInt("weeks")),
				values.toArray());
		return new WorklistPage(now, total, filter.page(), filter.size(), entries);
	}

	private static void addFilter(StringBuilder where, List<Object> values, String condition, String value) {
		if (value != null) {
			where.append(condition);
			values.add(value);
		}
	}
}
