package com.rohit.assignment.util;

import java.sql.SQLException;

import lombok.experimental.UtilityClass;

import org.springframework.transaction.TransactionTimedOutException;

/** Reads the Postgres error code. Error messages are never used, because they can contain member values. */
@UtilityClass
public class SqlStates {

	private static final String DEADLOCK = "40P01";
	private static final String LOCK_TIMEOUT = "55P03";
	private static final String QUERY_CANCELED = "57014";

	/** The first SQL state in the chain of causes, or null when the error did not come from the database. */
	public static String of(Throwable error) {
		for (Throwable cause = error; cause != null; cause = cause.getCause()) {
			if (cause instanceof SQLException sql && sql.getSQLState() != null) {
				return sql.getSQLState();
			}
		}
		return null;
	}

	public static boolean isDeadlock(Throwable error) {
		return DEADLOCK.equals(of(error));
	}

	/** Waited too long for a lock, for a query, or for the whole transaction. */
	public static boolean isTimeout(Throwable error) {
		String state = of(error);
		return LOCK_TIMEOUT.equals(state) || QUERY_CANCELED.equals(state) || error instanceof TransactionTimedOutException;
	}

	/** A short name that is safe to log and store: the SQL state, or the class name for other errors. */
	public static String describe(Throwable error) {
		String state = of(error);
		return state != null ? "SQL_" + state : error.getClass().getSimpleName();
	}
}
