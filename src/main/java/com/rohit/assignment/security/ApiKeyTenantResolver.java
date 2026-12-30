package com.rohit.assignment.security;

import java.util.Optional;

/** Finds the health plan behind an API key. Swap this to read keys from a database or an identity provider. */
public interface ApiKeyTenantResolver {

	Optional<String> resolve(String apiKey);
}
