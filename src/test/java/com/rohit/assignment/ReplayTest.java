package com.rohit.assignment;

import static com.rohit.assignment.support.Members.claim;
import static com.rohit.assignment.support.Members.member;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.rohit.assignment.model.IngestRun;
import com.rohit.assignment.support.IntegrationTest;

import org.junit.jupiter.api.Test;

/** The main promise to the plan: sending data again must never change the result. */
class ReplayTest extends IntegrationTest {

	private static final String DEC_14 = "2026-12-14";
	private static final String DEC_21 = "2026-12-21";
	private static final String DEC_28 = "2026-12-28";

	@Test
	void samePageTwiceChangesNothing() {
		var a = member("A");
		var b = member("B");
		assertThat(ingest(DEC_21, a, b).inserted()).isEqualTo(2);
		var before = goldenRows();

		IngestRun replay = ingest(DEC_21, a, b);

		assertThat(replay.unchanged()).isEqualTo(2);
		assertThat(replay.inserted() + replay.refreshed() + replay.rejected()).isZero();
		assertThat(goldenRows()).isEqualTo(before).hasSize(2);
		assertThat(count("source_record")).isEqualTo(2);
	}

	@Test
	void pageWithABadRowCanBeReplayed() {
		var bad = member("B", "open_gaps", "none");
		assertThat(ingest(DEC_21, member("A"), bad).rejected()).isEqualTo(1);
		assertThat(ingest(DEC_21, member("A"), bad)).extracting(IngestRun::unchanged, IngestRun::rejected).containsExactly(1, 1);
		assertThat(count("golden_record")).isEqualTo(1);
		assertThat(count("dead_letter")).isEqualTo(1);
	}

	@Test
	void sameRowTwiceInOnePageIsCountedOnce() {
		assertThat(ingest(DEC_21, member("A"), member("A"))).extracting(IngestRun::inserted, IngestRun::unchanged).containsExactly(1, 1);
	}

	@Test
	void valueThatReturnsInALaterSnapshotWinsAgain() {
		var x = member("A", "open_gaps", List.of("GSD"));
		var y = member("A", "open_gaps", List.of("GSD", "BCS-E"));
		ingest(DEC_14, x);
		ingest(DEC_21, y);
		assertThat(find("A").openGaps()).containsExactly("BCS-E", "GSD");

		assertThat(ingest(DEC_28, x).refreshed()).isEqualTo(1);
		assertThat(find("A").openGaps()).containsExactly("GSD");

		assertThat(ingest(DEC_28, x).unchanged()).isEqualTo(1);
		assertThat(ingest(DEC_14, x).unchanged()).isEqualTo(1); // an old page can not move the date back
		assertThat(find("A").openGaps()).containsExactly("GSD");
	}

	@Test
	void keyOrderDoesNotLookLikeNewData() {
		Map<String, Object> row = member("A", "risk_score", 2);
		ingest(DEC_21, row);
		Map<String, Object> reordered = new LinkedHashMap<>(new TreeMap<>(row));
		reordered.put("risk_score", new java.math.BigDecimal("2.00"));
		assertThat(ingest(DEC_21, reordered).unchanged()).isEqualTo(1);
	}

	@Test
	void pagesInAnyOrderGiveTheSameResult() {
		var older = member("A", "care_manager", "Old M.", "last_contact_at", "2026-10-01T10:00:00Z");
		var newer = member("A", "care_manager", "New M.", "last_contact_at", "2026-11-01T10:00:00Z");
		ingest(DEC_14, older);
		ingest(DEC_21, newer);
		var expected = goldenRows();

		jdbc.execute("TRUNCATE source_record, golden_record, member_identity");
		ingest(DEC_21, newer);
		ingest(DEC_14, older);

		assertThat(goldenRows()).isEqualTo(expected);
		assertThat(find("A").careManager()).isEqualTo("New M.");
	}

	@Test
	void claimsCanBeReplayedAndMayArriveBeforeTheMember() {
		var claim = claim("A", "GSD", "2026-12-23", "closes_gap");
		assertThat(ingestClaims(claim).inserted()).isEqualTo(1);
		assertThat(count("golden_record")).as("a claim alone is not a member").isZero();

		ingest(DEC_21, member("A"));
		assertThat(find("A").openGaps()).isEmpty();
		assertThat(find("A").closedGaps()).containsExactly("GSD");

		assertThat(ingestClaims(claim)).extracting(IngestRun::unchanged, IngestRun::refreshed).containsExactly(1, 0);
		assertThat(find("A").closedGaps()).containsExactly("GSD");
	}
}
