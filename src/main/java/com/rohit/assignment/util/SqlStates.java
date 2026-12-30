package com.rohit.assignment.util;

import java.sql.SQLException;

/** Reads the Postgres error code. Error messages are never used, because they can contain member values. */
public final class SqlStates {

	public static final String DEADLOCK = "40P01";
	public static final String LOCK_TIMEOUT = "55P03";
	public static final String QUERY_CANCELED = "57014";

	private SqlStates() {
	}

	public static String of(Throwable error) {
		for (Throwable cause = error; cause != null; cause = cause.getCause()) {
			if (cause instanceof SQLException sql && sql.getSQLState() != null) {
				return sql.getSQLState();
			}
		}
		return null;
	}
}
