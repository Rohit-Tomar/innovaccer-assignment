package com.rohit.assignment.util;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import lombok.experimental.UtilityClass;

import tools.jackson.databind.JsonNode;

/** Small helpers for reading messy JSON fields. A field that is missing, null, blank or unreadable gives empty. */
@UtilityClass
public class RowReader {

	private static final Pattern MEMBER_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

	/** Numbers and booleans are read as text too. Objects and lists are not. */
	public static Optional<String> text(JsonNode field) {
		return Optional.ofNullable(field)
				.filter(node -> node.isValueNode() && !node.isNull())
				.flatMap(node -> TextUtils.clean(node.asString()))
				.map(TextUtils::removeControlCharacters)
				.filter(text -> !text.isEmpty());
	}

	/** True when the source sent something, even if we cannot read it. */
	public static boolean isPresent(JsonNode field) {
		boolean objectOrList = field != null && !field.isValueNode();
		return objectOrList || text(field).isPresent();
	}

	public static boolean isValidMemberId(String memberId) {
		return MEMBER_ID.matcher(memberId).matches();
	}

	public static Optional<LocalDate> date(JsonNode field) {
		return text(field).flatMap(text -> parse(() -> LocalDate.parse(text)));
	}

	/** Reads an ISO time. Without a zone it is treated as UTC (documented assumption). */
	public static Optional<Instant> instant(JsonNode field) {
		return text(field).flatMap(text -> parse(() -> OffsetDateTime.parse(text).toInstant())
				.or(() -> parse(() -> LocalDateTime.parse(text).toInstant(ZoneOffset.UTC))));
	}

	/** The exception is dropped on purpose: its message contains the member's value. */
	private static <T> Optional<T> parse(Supplier<T> parser) {
		try {
			return Optional.of(parser.get());
		}
		catch (DateTimeException e) {
			return Optional.empty();
		}
	}
}
