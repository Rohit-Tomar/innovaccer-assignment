package com.rohit.assignment.mapper.source;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;

import tools.jackson.databind.JsonNode;

/** Hashes a row by meaning: key order and number style (2, 2.0) do not change the hash. */
public final class CanonicalJson {

	private CanonicalJson() {
	}

	public static String hash(JsonNode row) {
		StringBuilder text = new StringBuilder();
		write(row, text);
		return sha256(text.toString());
	}

	public static String sha256(String text) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void write(JsonNode node, StringBuilder out) {
		if (node.isObject()) {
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
		else if (node.isArray()) {
			out.append('[');
			node.forEach(item -> {
				write(item, out);
				out.append(',');
			});
			out.append(']');
		}
		else if (node.isNumber()) {
			// toString, not toPlainString: a value like 1e999999999 must not expand to a billion digits.
			out.append(node.decimalValue().stripTrailingZeros());
		}
		else if (node.isString()) {
			writeText(node.asString(), out);
		}
		else {
			out.append(node);
		}
	}

	// The length prefix keeps text such as "a,b" different from two values "a" and "b".
	private static void writeText(String text, StringBuilder out) {
		out.append('"').append(text.length()).append(':').append(text).append('"');
	}
}
