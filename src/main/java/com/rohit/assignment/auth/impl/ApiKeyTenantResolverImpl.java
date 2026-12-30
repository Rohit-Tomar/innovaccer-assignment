package com.rohit.assignment.auth.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.rohit.assignment.auth.ApiKeyTenantResolver;
import com.rohit.assignment.auth.AuthProperties;

import org.springframework.stereotype.Component;

@Component
public class ApiKeyTenantResolverImpl implements ApiKeyTenantResolver {

	private record Client(String tenant, byte[] keyHash) {
	}

	private final List<Client> clients = new ArrayList<>();

	public ApiKeyTenantResolverImpl(AuthProperties properties) {
		for (AuthProperties.ApiKey apiKey : properties.apiKeys()) {
			if (resolve(apiKey.key()).isPresent()) {
				throw new IllegalStateException("The same API key is configured twice");
			}
			clients.add(new Client(apiKey.tenant(), sha256(apiKey.key())));
		}
	}

	@Override
	public Optional<String> resolve(String apiKey) {
		byte[] hash = sha256(apiKey);
		String tenant = null;
		// Compares in constant time and checks every client, so response time gives no hint about a key.
		for (Client client : clients) {
			if (MessageDigest.isEqual(client.keyHash(), hash)) {
				tenant = client.tenant();
			}
		}
		return Optional.ofNullable(tenant);
	}

	private static byte[] sha256(String text) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
