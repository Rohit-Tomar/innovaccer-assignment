package com.rohit.assignment.concurrency;

import java.time.Duration;
import java.util.function.Supplier;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.util.SqlStates;

import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.stereotype.Component;

/**
 * Runs work again when Postgres stopped it because of a deadlock. Nothing else is retried: retrying a lock timeout
 * would make the caller wait several times longer. Use it outside a transaction, because each try needs a new one.
 */
@Component
public class DeadlockRetry {

	private final RetryTemplate retries;

	public DeadlockRetry(AppProperties properties) {
		this.retries = new RetryTemplate(RetryPolicy.builder()
				.predicate(SqlStates::isDeadlock)
				.maxRetries(properties.ingest().deadlockRetries())
				.delay(Duration.ZERO)
				.build());
	}

	/** When the retries are used up, the last error is thrown as it is. */
	public <T> T run(Supplier<T> work) {
		return retries.invoke(work);
	}
}
