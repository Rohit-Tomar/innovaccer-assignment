package com.rohit.assignment.auth;

import java.util.List;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Who may call us. Only the tenant found here is passed on to the rest of the application. */
@Validated
@ConfigurationProperties("app.auth")
public record AuthProperties(@NotBlank String header, @Valid @NotEmpty List<ApiKey> apiKeys, @NotNull Set<String> publicPaths) {

	public record ApiKey(@NotBlank String tenant, @NotBlank @Size(min = 16) String key) {

		@Override
		public String toString() {
			return "ApiKey[tenant=" + tenant + "]";
		}
	}
}
