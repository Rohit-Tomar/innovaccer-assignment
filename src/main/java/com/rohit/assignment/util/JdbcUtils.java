package com.rohit.assignment.util;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import lombok.experimental.UtilityClass;

import org.springframework.jdbc.support.SqlArrayValue;

/** Converts between Java values and Postgres arrays and timestamps. */
@UtilityClass
public class JdbcUtils {

	/** A query parameter of type text[]. Keeps the given order; null stays null. */
	public static SqlArrayValue textArray(Collection<?> values) {
		return new SqlArrayValue("text", values.stream().map(value -> Objects.toString(value, null)).toArray());
	}

	public static List<String> readTextArray(ResultSet row, String column) throws SQLException {
		return List.of((String[]) row.getArray(column).getArray());
	}

	/** The Postgres driver accepts OffsetDateTime, but not Instant. */
	public static OffsetDateTime toUtc(Instant instant) {
		return Optional.ofNullable(instant).map(value -> value.atOffset(ZoneOffset.UTC)).orElse(null);
	}

	public static Instant readInstant(ResultSet row, String column) throws SQLException {
		return Optional.ofNullable(row.getObject(column, OffsetDateTime.class)).map(OffsetDateTime::toInstant).orElse(null);
	}
}
