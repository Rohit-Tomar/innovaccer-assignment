package com.rohit.assignment;

import static com.rohit.assignment.support.Members.claim;
import static com.rohit.assignment.support.Members.member;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import com.rohit.assignment.dto.response.StatusResponse;
import com.rohit.assignment.service.StatusService;
import com.rohit.assignment.support.IntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class StatusTest extends IntegrationTest {

	@Autowired
	private StatusService status;

	@Test
	void emptyPlanHasNoLastIngest() {
		assertThat(status.status(TENANT).lastIngest()).isNull();
		assertThat(status.status(TENANT).counts().goldenRecords()).isZero();
	}

	@Test
	void countsOnlyTheCallersPlan() {
		ingestAs(OTHER_TENANT, "2026-12-21", member("Z"));
		ingest("2026-12-21",
				member("A", "first_name", "Liz", "last_name", "Shared"),
				member("B", "first_name", "Elizabeth", "last_name", "Shared"),
				member("C", "open_gaps", List.of("GSD", "BCS-E")),
				member("D", "outreach_opt_out", "Y", "risk_score", null),
				member("E", "deceased_date", "2026-01-01"),
				member("F", "open_gaps", "bad"));
		ingestClaims(claim("C", "GSD", "2026-12-23", "closes_gap"), claim("LATER", "GSD", "2026-12-23", "closes_gap"));

		StatusResponse result = status.status(TENANT);

		assertThat(result.counts()).isEqualTo(new StatusResponse.Counts(5, 4, 1, 0, 2, 2, 1, 1, 4, 1, 1, 1, 0));
		assertThat(result.dataFlags()).isEqualTo(Map.of("MISSING_RISK_SCORE", 1L));
		assertThat(result.lastIngest().source()).isEqualTo("CLAIMS");
		assertThat(result.lastIngest().inserted()).isEqualTo(2);
	}
}
