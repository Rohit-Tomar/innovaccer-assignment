package com.rohit.assignment.util;

import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.regex.Pattern;

import tools.jackson.databind.JsonNode;

/** Small helpers for reading messy JSON fields. Blank always becomes null. */
public final class RowReader {

	private static final Pattern MEMBER_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

	private RowReader() {
	}

	public static String text(JsonNode row, String field) {
		JsonNode node = row.get(field);
		if (node == null || node.isNull() || !node.isValueNode()) {
			return null;
		}
		// NFC makes "ö" typed in two different ways equal; control characters cannot be stored in Postgres.
		String text = Normalizer.normalize(node.asString(), Normalizer.Form.NFC).replaceAll("\\p{Cntrl}", "").strip();
		return text.isEmpty() ? null : text;
	}

	/** True when the source sent something, even if we cannot read it. */
	public static boolean isPresent(JsonNode row, String field) {
		JsonNode node = row.get(field);
		return node != null && !node.isNull() && (!node.isValueNode() || text(row, field) != null);
	}

	public static boolean isValidMemberId(String memberId) {
		return MEMBER_ID.matcher(memberId).matches();
	}

	public static LocalDate date(String text) {
		try {
			return text == null ? null : LocalDate.parse(text);
		}
		catch (DateTimeException e) {
			return null;
		}
	}

	/** Reads an ISO time. Without a zone it is treated as UTC (documented assumption). */
	public static Instant instant(String text) {
		if (text == null) {
			return null;
		}
		try {
			return OffsetDateTime.parse(text).toInstant();
		}
		catch (DateTimeException e) {
			try {
				return LocalDateTime.parse(text).toInstant(ZoneOffset.UTC);
			}
			catch (DateTimeException notATime) {
				return null;
			}
		}
	}
}
