package com.rohit.assignment.util;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

import lombok.experimental.UtilityClass;

/** The one place that decides how text is cleaned and compared. */
@UtilityClass
public class TextUtils {

	/** Null or blank gives empty. Otherwise the text is NFC normalized (both ways to type "ö" are equal) and stripped. */
	public static Optional<String> clean(String text) {
		return Optional.ofNullable(text)
				.filter(value -> !value.isBlank())
				.map(value -> Normalizer.normalize(value, Normalizer.Form.NFC).strip());
	}

	/** Control characters cannot be stored in Postgres. */
	public static String removeControlCharacters(String text) {
		return text.replaceAll("\\p{Cntrl}", "").strip();
	}

	/** Lower case, no accents or punctuation: "Engström" and "engstrom" are equal. Null gives "". */
	public static String normalizeName(String name) {
		if (name == null) {
			return "";
		}
		String withoutAccents = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("[^\\p{L}\\p{N}]", "");
		return lower(withoutAccents);
	}

	public static String upper(String text) {
		return text.toUpperCase(Locale.ROOT);
	}

	public static String lower(String text) {
		return text.toLowerCase(Locale.ROOT);
	}
}
