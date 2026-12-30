package com.rohit.assignment;

import static com.rohit.assignment.support.Members.claim;
import static com.rohit.assignment.support.Members.member;
import static com.rohit.assignment.support.Members.with;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import com.rohit.assignment.model.DataFlag;
import com.rohit.assignment.model.DoNotContactReason;
import com.rohit.assignment.service.GoldenRecordRebuilder;
import com.rohit.assignment.support.IntegrationTest;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PersonMergeTest extends IntegrationTest {

	private static final String DEC_21 = "2026-12-21";
	private static final String DEC_28 = "2026-12-28";

	@Autowired
	private GoldenRecordRebuilder rebuilder;

	private static Map<String, Object> margaret(Object... changes) {
		return with(member("A", "first_name", "Margaret", "last_name", "Shared"), changes);
	}

	private static Map<String, Object> peggy(Object... changes) {
		return with(member("B", "first_name", "Peggy", "last_name", "Shared"), changes);
	}

	private List<String> decisions() {
		return jdbc.queryForList("SELECT decision FROM merge_audit ORDER BY id", String.class);
	}

	@Test
	void twoIdsOfOnePersonBecomeOneRecordAndBothIdsFindIt() {
		ingest(DEC_21, margaret());
		ingest(DEC_21, peggy());

		assertThat(count("golden_record")).isEqualTo(1);
		assertThat(find("B")).usingRecursiveComparison().isEqualTo(find("A"));
		assertThat(find("B").memberIds()).containsExactly("A", "B");
		assertThat(decisions()).containsExactly("MERGED");
	}

	@Test
	void rebuildingAgainWritesNoNewAudit() {
		ingest(DEC_21, margaret(), peggy());
		var before = goldenRows();
		rebuilder.rebuild(TENANT, null, Set.of("A"));
		assertThat(decisions()).containsExactly("MERGED");
		assertThat(goldenRows()).isEqualTo(before);
	}

	@Test
	void changedPhoneSplitsThePersonAgain() {
		ingest(DEC_21, margaret(), peggy());
		ingest(DEC_28, peggy("phone", "(555) 555-0199"));

		assertThat(count("golden_record")).isEqualTo(2);
		assertThat(find("A").memberIds()).containsExactly("A");
		assertThat(find("B").phone()).isEqualTo("(555) 555-0199");
		assertThat(decisions()).containsExactly("MERGED", "SPLIT");
	}

	@Test
	void optOutOnEitherIdBlocksTheMergedPerson() {
		ingest(DEC_21, margaret(), peggy("outreach_opt_out", "TRUE"));
		assertThat(find("A").doNotContactReasons()).containsExactly(DoNotContactReason.OPTED_OUT);
	}

	@Test
	void claimOnTheOtherIdClosesTheGap() {
		ingest(DEC_21, margaret(), peggy());
		ingestClaims(claim("B", "GSD", "2026-12-23", "closes_gap"));
		assertThat(find("A").openGaps()).isEmpty();
	}

	@Test
	void blankPhonesNeverMatch() {
		ingest(DEC_21, margaret("phone", ""), peggy("phone", null));
		assertThat(count("golden_record")).isEqualTo(2);
		assertThat(find("A").dataFlags()).isEmpty();
	}

	@Test
	void similarPeopleWithoutProofGoToReviewAndOneOptOutStopsBoth() {
		ingest(DEC_21, margaret("last_contact_at", null), peggy("last_contact_at", null, "outreach_opt_out", "Y"));

		assertThat(count("golden_record")).isEqualTo(2);
		assertThat(find("A").dataFlags()).containsExactly(DataFlag.POSSIBLE_DUPLICATE);
		assertThat(find("A").doNotContactReasons()).containsExactly(DoNotContactReason.POSSIBLE_DUPLICATE_BLOCKED);
		assertThat(decisions()).containsExactly("REVIEW");
	}
}
