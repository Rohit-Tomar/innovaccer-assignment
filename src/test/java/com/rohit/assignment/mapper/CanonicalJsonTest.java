package com.rohit.assignment.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.rohit.assignment.mapper.source.CanonicalJson;
import com.rohit.assignment.support.Members;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CanonicalJsonTest {

	private static String hash(String json) {
		return CanonicalJson.hash(Members.JSON.readTree(json));
	}

	@Test
	void keyOrderAndNumberStyleDoNotMatter() {
		assertThat(hash("{\"a\":2,\"b\":{\"c\":1,\"d\":null}}")).isEqualTo(hash("{\"b\":{\"d\":null,\"c\":1.0},\"a\":2.00}"));
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = {
			"{\"a\":2}|{\"a\":\"2\"}",
			"{\"a\":null}|{\"a\":\"\"}",
			"{\"a\":null}|{}",
			"[\"a,b\"]|[\"a\",\"b\"]",
			"{\"a\":2.5}|{\"a\":2.51}" })
	void realDifferencesChangeTheHash(String first, String second) {
		assertThat(hash(first)).isNotEqualTo(hash(second));
	}

	@Test
	void hugeNumberIsHandledCheaply() {
		assertThat(hash("{\"a\":1e99999}")).hasSize(64);
	}
}
