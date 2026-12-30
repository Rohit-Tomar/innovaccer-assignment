package com.rohit.assignment.util;

import java.text.Normalizer;
import java.util.Optional;

import lombok.experimental.UtilityClass;

@UtilityClass
public class TextUtils {

	/** Blank becomes empty. NFC makes "ö" typed in two different ways equal. */
	public static Optional<String> clean(String text) {
		return Optional.ofNullable(text)
				.filter(value -> !value.isBlank())
				.map(value -> Normalizer.normalize(value, Normalizer.Form.NFC).strip());
	}
}
