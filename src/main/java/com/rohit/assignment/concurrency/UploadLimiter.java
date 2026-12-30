package com.rohit.assignment.concurrency;

import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.exception.errors.ServiceBusyException;

import org.springframework.stereotype.Component;

/**
 * Lets only a few uploads run at once and turns the others away. Use it before opening any database connection, so
 * uploads can never use up the pool that reads need.
 */
@Component
public class UploadLimiter {

	private final Semaphore permits;

	public UploadLimiter(AppProperties properties) {
		this.permits = new Semaphore(properties.ingest().maxParallel());
	}

	public <T> T run(Supplier<T> work) {
		if (!permits.tryAcquire()) {
			throw new ServiceBusyException();
		}
		try {
			return work.get();
		}
		finally {
			permits.release();
		}
	}
}
