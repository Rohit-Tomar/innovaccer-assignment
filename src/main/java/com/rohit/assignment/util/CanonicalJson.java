package com.rohit.assignment.util;

import java.util.Map;
import java.util.TreeMap;

import lombok.experimental.UtilityClass;

import tools.jackson.databind.JsonNode;

/**
 * Hashes a row by meaning: key order and number style (2, 2.0) do not change the hash.
 * Never change the text written here: hashes of saved rows would no longer match.
 */
@UtilityClass
public class CanonicalJson {

	public static String hash(JsonNode row) {
		StringBuilder text = new StringBuilder();
		write(row, text);
		return HashUtils.sha256Hex(text.toString());
	}

	private static void write(JsonNode node, StringBuilder out) {
		switch (node.getNodeType()) {
			case OBJECT -> writeObject(node, out);
			case ARRAY -> writeArray(node, out);
			case NUMBER -> writeNumber(node, out);
			case STRING -> writeText(node.asString(), out);
			default -> out.append(node); // true, false and null
		}
	}

	private static void writeObject(JsonNode node, StringBuilder out) {
		Map<String, JsonNode> sorted = new TreeMap<>();
		node.properties().forEach(entry -> sorted.put(entry.getKey(), entry.getValue()));
		out.append('{');
		sorted.forEach((key, value) -> {
			writeText(key, out);
			out.append(':');
			write(value, out);
			out.append(',');
		});
		out.append('}');
	}

	private static void writeArray(JsonNode node, StringBuilder out) {
		out.append('[');
		node.forEach(item -> {
			write(item, out);
			out.append(',');
		});
		out.append(']');
	}

	// toString, not toPlainString: a value like 1e999999999 must not expand to a billion digits.
	private static void writeNumber(JsonNode node, StringBuilder out) {
		out.append(node.decimalValue().stripTrailingZeros());
	}

	// The length prefix keeps text such as "a,b" different from two values "a" and "b".
	private static void writeText(String text, StringBuilder out) {
		out.append('"').append(text.length()).append(':').append(text).append('"');
	}
}
