package com.rohit.assignment;

import static com.rohit.assignment.support.Members.member;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import javax.sql.DataSource;

import com.rohit.assignment.exception.errors.ServiceBusyException;
import com.rohit.assignment.lock.RecordLock;
import com.rohit.assignment.model.IngestRun;
import com.rohit.assignment.support.IntegrationTest;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

@TestPropertySource(properties = "app.ingest.lock-timeout=1s")
class ConcurrencyTest extends IntegrationTest {

	private static final String DEC_21 = "2026-12-21";

	private final ExecutorService threads = Executors.newFixedThreadPool(3);

	@Autowired
	private RecordLock lock;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private DataSource dataSource;

	@AfterEach
	void stopThreads() {
		threads.shutdownNow();
	}

	/** Starts all uploads at the same moment. Three is the permit limit, so none is turned away. */
	private List<IngestRun> together(List<Callable<IngestRun>> uploads) throws Exception {
		CountDownLatch start = new CountDownLatch(1);
		List<Future<IngestRun>> running = new ArrayList<>();
		for (Callable<IngestRun> upload : uploads) {
			running.add(threads.submit(() -> {
				start.await();
				return upload.call();
			}));
		}
		start.countDown();
		List<IngestRun> results = new ArrayList<>();
		for (Future<IngestRun> run : running) {
			results.add(run.get(20, TimeUnit.SECONDS));
		}
		return results;
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object>[] rows(int size) {
		return IntStream.range(0, size).mapToObj(i -> member("M" + i)).toArray(Map[]::new);
	}

	@RepeatedTest(5)
	void samePageThreeTimesAtOnceIsSavedOnce() throws Exception {
		Callable<IngestRun> upload = () -> ingest(DEC_21, rows(25));
		List<IngestRun> runs = together(List.of(upload, upload, upload));

		assertThat(runs.stream().mapToInt(IngestRun::inserted).sum()).isEqualTo(25);
		assertThat(runs.stream().mapToInt(IngestRun::unchanged).sum()).isEqualTo(50);
		assertThat(count("golden_record")).isEqualTo(25);
	}

	@RepeatedTest(5)
	void twoIdsOfOnePersonInTwoFilesAtOnceBecomeOneRecord() throws Exception {
		together(List.of(
				() -> ingest(DEC_21, member("A", "first_name", "Liz", "last_name", "Shared")),
				() -> ingest(DEC_21, member("B", "first_name", "Elizabeth", "last_name", "Shared"))));

		assertThat(count("golden_record")).isEqualTo(1);
		assertThat(find("A").memberIds()).containsExactly("A", "B");
	}

	@RepeatedTest(5)
	void samePeopleInOppositeOrderDoNotDeadlock() throws Exception {
		Map<String, Object>[] forward = rows(60);
		List<Map<String, Object>> reversed = new ArrayList<>(List.of(rows(60)));
		Collections.reverse(reversed);
		reversed.forEach(row -> row.put("care_manager", "Manager B."));
		together(List.of(() -> ingest(DEC_21, forward), () -> ingest(DEC_21, reversed.toArray(forward.clone()))));

		assertThat(count("golden_record")).isEqualTo(60);
		assertThat(count("source_record")).isEqualTo(120);
	}

	@RepeatedTest(5)
	void sameBadRowsAtOnceDoNotDeadlock() throws Exception {
		Map<String, Object>[] bad = rows(30);
		for (Map<String, Object> row : bad) {
			row.put("open_gaps", "none");
		}
		List<Map<String, Object>> reversed = new ArrayList<>(List.of(bad));
		Collections.reverse(reversed);
		together(List.of(() -> ingest(DEC_21, bad), () -> ingest(DEC_21, reversed.toArray(bad.clone()))));
		assertThat(count("dead_letter")).isEqualTo(30);
	}

	@Test
	void lockTimeoutAnswersBusyOnceAndFreesEverything() throws Exception {
		CountDownLatch held = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		Future<?> holder = threads.submit(() -> transaction.executeWithoutResult(status -> {
			lock.lockMembers(TENANT, java.util.Set.of("A"));
			held.countDown();
			try {
				release.await();
			}
			catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}));
		held.await();

		long start = System.nanoTime();
		assertThatThrownBy(() -> ingest(DEC_21, member("A"))).isInstanceOf(ServiceBusyException.class);
		assertThat(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)).as("not retried").isBetween(900L, 1900L);

		// Another person, and another plan's member with the same ID, are not blocked.
		assertThat(ingest(DEC_21, member("B")).inserted()).isEqualTo(1);
		assertThat(ingestAs(OTHER_TENANT, DEC_21, member("A")).inserted()).isEqualTo(1);

		release.countDown();
		holder.get(5, TimeUnit.SECONDS);
		assertThat(ingest(DEC_21, member("A")).inserted()).isEqualTo(1);
		assertThat(jdbc.queryForList("SELECT error_type FROM ingest_run WHERE status = 'FAILED'", String.class))
				.containsExactly("SQL_55P03");
	}

	@Test
	void failureLeavesNoDataButOneFailedRunAndFreesPermitAndConnection() throws Exception {
		jdbc.execute("ALTER TABLE merge_audit ADD CONSTRAINT break_it CHECK (tenant_id <> 'plan-a')");
		try {
			// More failures than permits or connections: a leak would make a later attempt hang or answer "busy".
			for (int i = 0; i < 8; i++) {
				assertThatThrownBy(() -> ingest(DEC_21, member("A", "first_name", "Liz", "last_name", "Shared"),
						member("B", "first_name", "Beth", "last_name", "Shared"))).isNotInstanceOf(ServiceBusyException.class);
			}
			assertThat(count("source_record") + count("golden_record")).isZero();
			assertThat(jdbc.queryForObject("SELECT count(*) FROM ingest_run WHERE status = 'FAILED'", Integer.class)).isEqualTo(8);
		}
		finally {
			jdbc.execute("ALTER TABLE merge_audit DROP CONSTRAINT break_it");
		}
		assertThat(ingest(DEC_21, member("A")).inserted()).isEqualTo(1);
		try (Connection connection = dataSource.getConnection()) {
			assertThat(connection.isValid(1)).isTrue();
		}
	}
}
