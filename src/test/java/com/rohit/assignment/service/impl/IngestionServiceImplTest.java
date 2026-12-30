package com.rohit.assignment.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.rohit.assignment.concurrency.DeadlockRetry;
import com.rohit.assignment.concurrency.UploadLimiter;
import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.IngestStatus;
import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.exception.errors.ServiceBusyException;
import com.rohit.assignment.mapper.source.MapperRegistry;
import com.rohit.assignment.mapper.source.MemberRecordFactory;
import com.rohit.assignment.mapper.source.impl.MemberV1MapperImpl;
import com.rohit.assignment.model.IngestBatch;
import com.rohit.assignment.model.IngestRun;
import com.rohit.assignment.repository.IngestRunRepository;
import com.rohit.assignment.service.IngestionService;
import com.rohit.assignment.service.PageProcessor;
import com.rohit.assignment.support.Members;
import com.rohit.assignment.support.TestSettings;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.dao.PessimisticLockingFailureException;

class IngestionServiceImplTest {

	private static final IngestBatch BATCH = new IngestBatch(SourceType.MEMBERS, "v1", LocalDate.of(2026, 12, 21), List.of());

	private final PageProcessor processor = mock(PageProcessor.class);
	private final IngestRunRepository runs = mock(IngestRunRepository.class);
	private final AppProperties settings = TestSettings.load();
	private final IngestionService service = new IngestionServiceImpl(processor, new MapperRegistry(List.of(new MemberV1MapperImpl(Members.JSON, new MemberRecordFactory(settings), settings))), runs,
			new UploadLimiter(settings), new DeadlockRetry(settings), new IngestionMonitor(new SimpleMeterRegistry()),
			settings, Clock.systemUTC());

	/** Both errors use the same Spring exception type, so only the SQL state can tell them apart. */
	private static RuntimeException databaseError(String state) {
		return new PessimisticLockingFailureException("hidden", new SQLException("hidden", state));
	}

	@Test
	void deadlockIsRetried() {
		IngestRun done = IngestRun.builder().runId(UUID.randomUUID()).source(SourceType.MEMBERS)
				.status(IngestStatus.SUCCESS).finishedAt(Instant.now()).build();
		when(processor.process(any(), any(), any())).thenThrow(databaseError("40P01"), databaseError("40P01")).thenReturn(done);

		assertThat(service.ingest("t", BATCH)).isSameAs(done);
		verify(processor, times(3)).process(any(), any(), any());
	}

	@Test
	void lockTimeoutIsNotRetried() {
		when(processor.process(any(), any(), any())).thenThrow(databaseError("55P03"));

		assertThatThrownBy(() -> service.ingest("t", BATCH)).isInstanceOf(ServiceBusyException.class);
		verify(processor, times(1)).process(any(), any(), any());
		verify(runs).save(any(), any());
	}

	@Test
	void retriesEndAfterTheConfiguredLimit() {
		when(processor.process(any(), any(), any())).thenThrow(databaseError("40P01"));

		assertThatThrownBy(() -> service.ingest("t", BATCH)).isInstanceOf(ServiceBusyException.class);
		verify(processor, times(4)).process(any(), any(), any());
	}

	@Test
	void aSwitchedOffVersionIsRefusedBeforeAnyWork() {
		new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
				.withUserConfiguration(Settings.class).withPropertyValues("MEMBER_SCHEMA_VERSIONS=v2").run(context -> {
					AppProperties v2Only = context.getBean(AppProperties.class);
					IngestionService afterCutover = new IngestionServiceImpl(processor,
							new MapperRegistry(List.of(new MemberV1MapperImpl(Members.JSON, new MemberRecordFactory(v2Only), v2Only))),
							runs, new UploadLimiter(v2Only), new DeadlockRetry(v2Only), new IngestionMonitor(new SimpleMeterRegistry()),
							v2Only, Clock.systemUTC());

					assertThatThrownBy(() -> afterCutover.ingest("t", BATCH)).hasMessage("SCHEMA_VERSION_OFF");
				});
		verifyNoInteractions(processor, runs);
	}

	@EnableConfigurationProperties(AppProperties.class)
	static class Settings {
	}
}
