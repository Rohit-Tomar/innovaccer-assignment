package com.rohit.assignment.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.rohit.assignment.config.AppProperties;

import org.springframework.stereotype.Component;

@Component
public class ConfiguredApiKeyTenantResolver implements ApiKeyTenantResolver {

	private record Client(String tenant, byte[] keyHash) {
	}

	private final List<Client> clients = new ArrayList<>();

	public ConfiguredApiKeyTenantResolver(AppProperties properties) {
		for (AppProperties.ApiKey apiKey : properties.security().apiKeys()) {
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
