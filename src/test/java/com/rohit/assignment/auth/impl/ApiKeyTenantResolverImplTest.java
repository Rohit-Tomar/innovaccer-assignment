package com.rohit.assignment.auth.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;

import com.rohit.assignment.auth.AuthProperties;
import com.rohit.assignment.auth.AuthProperties.ApiKey;

import org.junit.jupiter.api.Test;

class ApiKeyTenantResolverImplTest {

	private static final ApiKey PLAN_A = new ApiKey("plan-a", "test-key-for-plan-a");
	private static final ApiKey PLAN_B = new ApiKey("plan-b", "test-key-for-plan-b");

	private static ApiKeyTenantResolverImpl resolver(ApiKey... keys) {
		return new ApiKeyTenantResolverImpl(new AuthProperties("X-API-Key", List.of(keys), Set.of()));
	}

	@Test
	void findsThePlanOfEachKey() {
		ApiKeyTenantResolverImpl resolver = resolver(PLAN_A, PLAN_B);
		assertThat(resolver.resolve(PLAN_A.key())).contains("plan-a");
		assertThat(resolver.resolve(PLAN_B.key())).contains("plan-b");
		assertThat(resolver.resolve("unknown-key")).isEmpty();
	}

	@Test
	void theSameKeyTwiceStopsStartupWithoutShowingTheKey() {
		assertThatThrownBy(() -> resolver(PLAN_A, new ApiKey("plan-b", PLAN_A.key())))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageNotContaining(PLAN_A.key());
	}
}
