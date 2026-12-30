package com.rohit.assignment.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

@UtilityClass
public class HashUtils {

	private static final String ALGORITHM = "SHA-256";

	/** Every Java runtime has SHA-256, so the checked exception can never happen. */
	@SneakyThrows(NoSuchAlgorithmException.class)
	public static byte[] sha256(String text) {
		return MessageDigest.getInstance(ALGORITHM).digest(text.getBytes(StandardCharsets.UTF_8));
	}

	public static String sha256Hex(String text) {
		return HexFormat.of().formatHex(sha256(text));
	}
}
