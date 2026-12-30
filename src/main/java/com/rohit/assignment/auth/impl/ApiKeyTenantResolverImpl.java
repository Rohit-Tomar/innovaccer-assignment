package com.rohit.assignment.auth.impl;

import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;

import com.rohit.assignment.auth.ApiKeyTenantResolver;
import com.rohit.assignment.auth.AuthProperties;
import com.rohit.assignment.auth.AuthProperties.ApiKey;
import com.rohit.assignment.util.HashUtils;

import org.springframework.stereotype.Component;

/** Reads the keys from the settings and keeps only their hashes. */
@Component
public class ApiKeyTenantResolverImpl implements ApiKeyTenantResolver {

	private record Client(String tenant, byte[] keyHash) {
	}

	private final List<Client> clients;

	public ApiKeyTenantResolverImpl(AuthProperties properties) {
		validateKeysAreUnique(properties.apiKeys());
		this.clients = properties.apiKeys().stream()
				.map(apiKey -> new Client(apiKey.tenant(), HashUtils.sha256(apiKey.key())))
				.toList();
	}

	@Override
	public Optional<String> resolve(String apiKey) {
		byte[] hash = HashUtils.sha256(apiKey);
		Optional<String> tenant = Optional.empty();
		// Compares in constant time and checks every client, so response time gives no hint about a key.
		for (Client client : clients) {
			if (MessageDigest.isEqual(client.keyHash(), hash)) {
				tenant = Optional.of(client.tenant());
			}
		}
		return tenant;
	}

	// With a shared key we could not tell which plan is calling.
	private static void validateKeysAreUnique(List<ApiKey> apiKeys) {
		long uniqueKeys = apiKeys.stream().map(ApiKey::key).distinct().count();
		if (uniqueKeys < apiKeys.size()) {
			throw new IllegalStateException("The same API key is configured twice");
		}
	}
}
