package com.rohit.assignment;

import static com.rohit.assignment.support.Members.claim;
import static com.rohit.assignment.support.Members.gap;
import static com.rohit.assignment.support.Members.member;
import static com.rohit.assignment.support.Members.memberV2;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.Map;

import com.rohit.assignment.enums.DoNotContactReason;
import com.rohit.assignment.model.DeadLetter;
import com.rohit.assignment.model.IngestRun;
import com.rohit.assignment.service.StatusService;
import com.rohit.assignment.support.IntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The overlap: v1 and v2 rows for the same member, in any order, must give one correct golden record. */
class SchemaV2Test extends IntegrationTest {

	private static final String EXPORT = "2026-12-21"; // the v1 export date
	private static final String LATER = "2026-12-26T09:00:00Z";
	private static final String CALL = "2026-11-13T23:23:00Z";

	@Autowired
	private StatusService status;

	private void emptyTables() {
		jdbc.execute("TRUNCATE source_record, golden_record, member_identity, merge_audit");
	}

	@Test
	void sameMemberInBothVersionsIsOneRecordInAnyOrder() {
		// v1 claims a call after its own export date. That impossible time must not beat v2.
		var v1 = member("A", "care_manager", "Old M.", "last_contact_at", "2026-12-29T06:00:00Z");
		var v2 = memberV2("A", LATER, "assigned_cm", "New M.", "gaps", List.of(gap("GSD", "closed"), gap("BCS-E", "open")));
		ingest(EXPORT, v1);
		ingestV2(v2);
		var expected = goldenRows();

		assertThat(expected).hasSize(1);
		assertThat(find("A").careManager()).isEqualTo("New M.");
		assertThat(find("A").lastContactAt()).hasToString("2026-12-01T10:00:00Z");
		assertThat(find("A").openGaps()).containsExactly("BCS-E");
		assertThat(find("A").closedGaps()).containsExactly("GSD");

		emptyTables();
		ingestV2(v2);
		ingest(EXPORT, v1);
		assertThat(goldenRows()).isEqualTo(expected);
	}

	@Test
	void replayingEitherVersionChangesNothing() {
		ingest(EXPORT, member("A"));
		ingestV2(memberV2("A", LATER), memberV2("B", LATER));
		var before = goldenRows();

		assertThat(ingestV2(memberV2("A", LATER), memberV2("B", LATER)).unchanged()).isEqualTo(2);
		assertThat(ingest(EXPORT, member("A"))).extracting(IngestRun::unchanged, IngestRun::inserted).containsExactly(1, 0);
		assertThat(goldenRows()).isEqualTo(before).hasSize(2);
	}

	@Test
	void anOlderV2RowDoesNotReplaceNewerData() {
		ingest(EXPORT, member("A", "care_manager", "New M."));
		ingestV2(memberV2("A", "2026-12-20T09:00:00Z", "assigned_cm", "Old M."));
		assertThat(find("A").careManager()).isEqualTo("New M.");
	}

	@Test
	void theLaterOfTwoV2RowsOnOneDayWins() {
		ingestV2(memberV2("A", "2026-12-26T18:00:00Z", "gaps", List.of(gap("GSD", "closed"))));
		ingestV2(memberV2("A", "2026-12-26T08:00:00Z"));
		assertThat(find("A").openGaps()).isEmpty();
	}

	@Test
	void optOutAndDeathAreNeverUndoneByTheOtherVersion() {
		ingest(EXPORT, member("A", "outreach_opt_out", "Y"), member("B"), member("C"));
		ingestV2(memberV2("A", LATER), memberV2("B", LATER, "consent", Map.of("outreach", "withdrawn")),
				memberV2("C", LATER, "deceased_on", "2026-12-18"));
		ingest("2026-12-28", member("A"), member("B"), member("C")); // a later v1 replay

		assertThat(find("A").doNotContactReasons()).containsExactly(DoNotContactReason.OPTED_OUT);
		assertThat(find("B").doNotContactReasons()).containsExactly(DoNotContactReason.OPTED_OUT);
		assertThat(find("C").doNotContactReasons()).containsExactly(DoNotContactReason.DECEASED);
	}

	@Test
	void aClaimKeepsTheGapClosedWhenV2StillSaysOpen() {
		ingest(EXPORT, member("A"));
		ingestClaims(claim("A", "GSD", "2026-12-23", "closes_gap"));
		ingestV2(memberV2("A", LATER));
		assertThat(find("A").openGaps()).isEmpty();
		assertThat(find("A").closedGaps()).containsExactly("GSD");
	}

	@Test
	void aMergedPersonStaysMergedAndShowsV2() {
		var name = Map.of("given", "Peggy", "family", "Shared");
		ingest(EXPORT, member("A", "first_name", "Margaret", "last_name", "Shared", "last_contact_at", CALL),
				member("B", "first_name", "Peggy", "last_name", "Shared", "last_contact_at", CALL, "open_gaps", List.of("BCS-E")));
		assertThat(count("golden_record")).isEqualTo(1);

		// Only one of the two IDs has arrived in v2 so far.
		ingestV2(memberV2("B", LATER, "name", name, "assigned_cm", "New M.", "gaps", List.of(gap("BCS-E", "closed"))));

		assertThat(count("golden_record")).isEqualTo(1);
		assertThat(find("A")).usingRecursiveComparison().isEqualTo(find("B"));
		assertThat(find("A").careManager()).isEqualTo("New M.");
		assertThat(find("A").openGaps()).as("still reported by the v1 row of the other ID").containsExactly("GSD");
		assertThat(find("A").closedGaps()).containsExactly("BCS-E");
	}

	@Test
	void v1OnlyMembersStayOnTheList() {
		ingest(EXPORT, member("A"), member("B"));
		ingestV2(memberV2("B", LATER));
		assertThat(find("A").openGaps()).containsExactly("GSD");
		assertThat(count("golden_record")).isEqualTo(2);
	}

	@Test
	void everyV2RowKeepsItsOwnDate() {
		var a = memberV2("A", "2026-12-22T10:00:00Z");
		var b = memberV2("B", LATER);
		ingestV2(a, b);
		assertThat(find("A").snapshotDate()).isEqualTo("2026-12-22");
		assertThat(find("B").snapshotDate()).isEqualTo("2026-12-26");
		assertThat(ingestV2(b, a)).as("another row order is still a replay")
				.extracting(IngestRun::unchanged, IngestRun::refreshed).containsExactly(2, 0);
	}

	@Test
	void theNewerIdOfAMergedPersonDecidesWhetherAGapIsClosed() {
		var name = Map.of("given", "Testa", "family", "Shared");
		ingestV2(memberV2("A", "2026-12-22T10:00:00Z", "name", name, "gaps", List.of(gap("GSD", "closed"), gap("BCS-E", "open"))),
				memberV2("B", LATER, "name", name, "gaps", List.of(gap("GSD", "open"), gap("BCS-E", "closed"))));

		assertThat(find("A").memberIds()).containsExactly("A", "B");
		assertThat(find("A").openGaps()).containsExactly("GSD");
		assertThat(find("A").closedGaps()).containsExactly("BCS-E");
	}

	@Test
	void rowsSetAsideCanBeListedWhateverTheyContain() {
		ingestV2(memberV2("A", LATER, "gaps", "bad", "sex", "\u0000"), memberV2("B", LATER, "member_ref", "Ann Smith"));
		assertThat(status.deadLetters(TENANT)).extracting(DeadLetter::memberId, DeadLetter::field)
				.containsExactlyInAnyOrder(tuple("A", "gaps"), tuple(null, "member_ref"));
	}
}
