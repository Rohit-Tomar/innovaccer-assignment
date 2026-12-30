package com.rohit.assignment;

import static com.rohit.assignment.support.Members.claim;
import static com.rohit.assignment.support.Members.member;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.rohit.assignment.model.WorklistFilter;
import com.rohit.assignment.model.WorklistPage;
import com.rohit.assignment.repository.WorklistRepository;
import com.rohit.assignment.support.IntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class WorklistTest extends IntegrationTest {

	private static final String DEC_21 = "2026-12-21";
	private static final Instant NOW = Instant.parse("2026-12-30T12:00:00Z");

	@Autowired
	private WorklistRepository worklist;

	private WorklistPage search(String careManager, String measure, String language, int page, int size) {
		return worklist.findRanked(TENANT, new WorklistFilter(careManager, measure, language, page, size), NOW);
	}

	private List<String> ids(WorklistPage page) {
		return page.entries().stream().map(entry -> entry.member().primaryMemberId()).toList();
	}

	@Test
	void priorityIsRiskTimesGapsPlusWeeks() {
		ingest(DEC_21,
				member("TWO-GAPS", "risk_score", 3, "open_gaps", List.of("GSD", "BCS-E"), "last_contact_at", "2026-11-25T12:00:00Z"),
				member("ALMOST-A-WEEK", "risk_score", 1.5, "last_contact_at", "2026-12-23T12:00:01Z"),
				member("EXACTLY-A-WEEK", "risk_score", 1.5, "last_contact_at", "2026-12-23T12:00:00Z"),
				member("LONG-AGO", "risk_score", 1, "last_contact_at", "2026-01-01T00:00:00Z"),
				member("NEVER", "risk_score", 2.25, "last_contact_at", null),
				member("FUTURE", "risk_score", 4, "last_contact_at", "2027-02-01T00:00:00Z"),
				member("NO-RISK", "risk_score", null, "last_contact_at", "2026-12-16T12:00:00Z"));

		assertThat(search(null, null, null, 0, 50).entries())
				.extracting(e -> e.member().primaryMemberId(), e -> e.priority().compareTo(new BigDecimal(expected(e.member().primaryMemberId()))), e -> e.weeksSinceContact())
				.containsExactly(
						tuple("NEVER", 0, 12), tuple("LONG-AGO", 0, 12), tuple("TWO-GAPS", 0, 5), tuple("FUTURE", 0, 0),
						tuple("EXACTLY-A-WEEK", 0, 1), tuple("NO-RISK", 0, 2), tuple("ALMOST-A-WEEK", 0, 0));
	}

	/** Worked out by hand from the formula, not by the code under test. */
	private static String expected(String id) {
		return switch (id) {
			case "TWO-GAPS" -> "11";
			case "ALMOST-A-WEEK" -> "1.5";
			case "EXACTLY-A-WEEK" -> "2.5";
			case "LONG-AGO" -> "13";
			case "NEVER" -> "14.25";
			case "FUTURE" -> "4";
			default -> "2";
		};
	}

	@Test
	void tiesGoToHigherRiskThenMemberId() {
		ingest(DEC_21,
				member("C", "risk_score", 2, "last_contact_at", "2026-12-16T12:00:00Z"),
				member("B", "risk_score", 2, "last_contact_at", "2026-12-16T12:00:00Z"),
				member("D", "risk_score", 4, "last_contact_at", "2026-12-30T11:00:00Z"));
		assertThat(ids(search(null, null, null, 0, 10))).containsExactly("D", "B", "C");
	}

	@Test
	void leavesOutEveryoneWhoMustNotOrNeedNotBeCalled() {
		ingest(DEC_21, member("OK"), member("OPTED-OUT", "outreach_opt_out", "1"), member("UNCLEAR", "outreach_opt_out", "?"),
				member("DECEASED", "deceased_date", "2026-01-01"), member("NO-GAPS", "open_gaps", List.of()), member("CLOSED"));
		ingestClaims(claim("CLOSED", "GSD", "2026-12-23", "closes_gap"));

		assertThat(ids(search(null, null, null, 0, 10))).containsExactly("OK");
		assertThat(find("OPTED-OUT").doNotContact()).as("kept and flagged").isTrue();
	}

	@Test
	void filtersAndPages() {
		ingest(DEC_21,
				member("A", "care_manager", "Engström K.", "open_gaps", List.of("BCS-E"), "risk_score", 3),
				member("B", "care_manager", "Engström K.", "preferred_language", "ES", "risk_score", 2),
				member("C", "risk_score", 1));

		assertThat(ids(search("Engström K.", null, null, 0, 10))).containsExactly("A", "B");
		assertThat(ids(search(null, "BCS-E", null, 0, 10))).containsExactly("A");
		assertThat(ids(search(null, null, "es", 0, 10))).containsExactly("B");
		WorklistPage second = search(null, null, null, 1, 2);
		assertThat(ids(second)).containsExactly("C");
		assertThat(second.total()).isEqualTo(3);
	}

	@Test
	void showsOnlyTheCallersOwnPlan() {
		ingest(DEC_21, member("A"));
		ingestAs(OTHER_TENANT, DEC_21, member("A", "care_manager", "Other Plan"));

		assertThat(search(null, null, null, 0, 10).entries()).singleElement()
				.satisfies(entry -> assertThat(entry.member().careManager()).isEqualTo("Manager A."));
		assertThat(members.find(OTHER_TENANT, "A").careManager()).isEqualTo("Other Plan");
	}
}
