package com.rohit.assignment.support;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import java.time.LocalDate;

import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.IngestBatch;
import com.rohit.assignment.model.IngestRun;
import com.rohit.assignment.service.IngestionService;
import com.rohit.assignment.service.MemberService;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Runs against a real Postgres, because locks and upserts cannot be tested honestly with a fake. */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class IntegrationTest {

	protected static final String TENANT = "plan-a";
	protected static final String OTHER_TENANT = "plan-b";
	protected static final String KEY = "test-key-for-plan-a";
	protected static final String OTHER_KEY = "test-key-for-plan-b";

	// Started once and shared by all test classes; Testcontainers removes it at the end.
	private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");

	static {
		POSTGRES.start();
	}

	@DynamicPropertySource
	static void settings(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", () -> POSTGRES.getJdbcUrl() + "&logServerErrorDetail=false");
		registry.add("spring.datasource.username", POSTGRES::getUsername);
		registry.add("spring.datasource.password", POSTGRES::getPassword);
		registry.add("app.auth.api-keys[0].tenant", () -> TENANT);
		registry.add("app.auth.api-keys[0].key", () -> KEY);
		registry.add("app.auth.api-keys[1].tenant", () -> OTHER_TENANT);
		registry.add("app.auth.api-keys[1].key", () -> OTHER_KEY);
	}

	@Autowired
	protected JdbcTemplate jdbc;

	@Autowired
	protected IngestionService ingestion;

	@Autowired
	protected MemberService members;

	@BeforeEach
	void emptyDatabase() {
		jdbc.execute("TRUNCATE source_record, golden_record, member_identity, merge_audit, dead_letter, ingest_run");
	}

	@SafeVarargs
	protected final IngestRun ingest(String snapshot, Map<String, Object>... rows) {
		return ingestAs(TENANT, snapshot, rows);
	}

	@SafeVarargs
	protected final IngestRun ingestAs(String tenant, String snapshot, Map<String, Object>... rows) {
		return ingestion.ingest(tenant, page(snapshot, rows));
	}

	@SafeVarargs
	protected final IngestRun ingestV2(Map<String, Object>... rows) {
		return ingestion.ingest(TENANT, new IngestBatch(SourceType.MEMBERS, "v2", null, Stream.of(rows).map(Members::json).toList()));
	}

	@SafeVarargs
	protected final IngestRun ingestClaims(Map<String, Object>... rows) {
		return ingestion.ingest(TENANT, new IngestBatch(SourceType.CLAIMS, "v1", null, Stream.of(rows).map(Members::json).toList()));
	}

	@SafeVarargs
	protected static IngestBatch page(String snapshot, Map<String, Object>... rows) {
		return new IngestBatch(SourceType.MEMBERS, "v1", LocalDate.parse(snapshot), Stream.of(rows).map(Members::json).toList());
	}

	protected GoldenRecord find(String memberId) {
		return members.find(TENANT, memberId);
	}

	protected int count(String table) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
	}

	protected List<Map<String, Object>> goldenRows() {
		return jdbc.queryForList("SELECT to_jsonb(g) - 'updated_at' AS row FROM golden_record g ORDER BY tenant_id, primary_member_id")
				.stream().map(row -> Map.<String, Object>of("row", row.get("row").toString())).toList();
	}
}
