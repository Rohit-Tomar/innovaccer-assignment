package com.rohit.assignment.mapper.source;

import java.util.Set;

import com.rohit.assignment.config.AppProperties.OptOut;
import com.rohit.assignment.enums.OptOutStatus;
import com.rohit.assignment.util.RowReader;
import com.rohit.assignment.util.TextUtils;

import lombok.experimental.UtilityClass;

import tools.jackson.databind.JsonNode;

/** Compares a consent field with the configured words. Each export version has its own words. */
@UtilityClass
public class OptOutReader {

	public static OptOutStatus read(JsonNode field, OptOut words) {
		if (!RowReader.isPresent(field)) {
			return OptOutStatus.BLANK;
		}
		return RowReader.text(field).map(answer -> compare(answer, words)).orElse(OptOutStatus.UNRECOGNISED);
	}

	private static OptOutStatus compare(String answer, OptOut words) {
		if (isOneOf(words.optedOutValues(), answer)) {
			return OptOutStatus.OPTED_OUT;
		}
		return isOneOf(words.optedInValues(), answer) ? OptOutStatus.OPTED_IN : OptOutStatus.UNRECOGNISED;
	}

	private static boolean isOneOf(Set<String> values, String answer) {
		return values.stream().map(TextUtils::upper).anyMatch(TextUtils.upper(answer)::equals);
	}
}
