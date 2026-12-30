package com.rohit.assignment.repository.impl;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.mapper.row.GoldenRecordRowMapper;
import com.rohit.assignment.model.WorklistEntry;
import com.rohit.assignment.model.WorklistFilter;
import com.rohit.assignment.model.WorklistPage;
import com.rohit.assignment.repository.WorklistRepository;
import com.rohit.assignment.util.JdbcUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

/**
 * Priority agreed at kickoff: risk score x open gaps + full weeks since the last contact. This SQL is the only place
 * the formula exists. A contact in the future counts as 0 weeks.
 */
@Repository
@RequiredArgsConstructor
public class WorklistRepositoryImpl implements WorklistRepository {

	private static final long SECONDS_PER_WEEK = Duration.ofDays(7).toSeconds();

	private static final String CALLABLE = """
			FROM golden_record
			WHERE tenant_id = :tenantId AND NOT do_not_contact AND cardinality(open_gaps) > 0
			""";

	private static final String RANKED = """
			SELECT scored.*, risk * cardinality(open_gaps) + weeks AS priority
			FROM (SELECT *, coalesce(risk_score, :missingRiskScore) AS risk,
					CASE WHEN last_contact_at IS NULL THEN :neverContactedWeeks
						ELSE least(:maxWeeks, greatest(0,
							floor(extract(epoch FROM (:now::timestamptz - last_contact_at)) / :secondsPerWeek)))
					END::integer AS weeks
				%s) scored
			ORDER BY priority DESC, risk DESC, primary_member_id
			LIMIT :size OFFSET :offset
			""";

	private final NamedParameterJdbcTemplate jdbc;
	private final GoldenRecordRowMapper members;
	private final AppProperties properties;

	@Override
	public WorklistPage findRanked(String tenantId, WorklistFilter filter, Instant now) {
		String callable = CALLABLE + conditions(filter);
		SqlParameterSource parameters = parameters(tenantId, filter, now);

		long total = jdbc.queryForObject("SELECT count(*) " + callable, parameters, Long.class);
		List<WorklistEntry> entries = jdbc.query(RANKED.formatted(callable), parameters, this::toEntry);
		return new WorklistPage(now, total, filter.page(), filter.size(), entries);
	}

	/** Only fixed text goes into the SQL; the values themselves are always bound as parameters. */
	private static String conditions(WorklistFilter filter) {
		StringBuilder conditions = new StringBuilder();
		if (filter.careManager() != null) {
			conditions.append(" AND care_manager = :careManager");
		}
		if (filter.measure() != null) {
			conditions.append(" AND :measure = ANY (open_gaps)");
		}
		if (filter.language() != null) {
			conditions.append(" AND preferred_language = :language");
		}
		return conditions.toString();
	}

	private SqlParameterSource parameters(String tenantId, WorklistFilter filter, Instant now) {
		AppProperties.Priority priority = properties.priority();
		return new MapSqlParameterSource()
				.addValue("tenantId", tenantId)
				.addValue("careManager", filter.careManager())
				.addValue("measure", filter.measure())
				.addValue("language", filter.language())
				.addValue("missingRiskScore", priority.missingRiskScore())
				.addValue("neverContactedWeeks", priority.neverContactedWeeks())
				.addValue("maxWeeks", priority.maxWeeks())
				.addValue("now", JdbcUtils.toUtc(now))
				.addValue("secondsPerWeek", SECONDS_PER_WEEK)
				.addValue("size", filter.size())
				.addValue("offset", (long) filter.page() * filter.size());
	}

	private WorklistEntry toEntry(ResultSet row, int rowNumber) throws SQLException {
		return new WorklistEntry(members.mapRow(row, rowNumber), row.getBigDecimal("priority").stripTrailingZeros(),
				row.getInt("weeks"));
	}
}
