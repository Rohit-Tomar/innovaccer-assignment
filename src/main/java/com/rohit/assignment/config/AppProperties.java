package com.rohit.assignment.config;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/** Every tunable value, checked at startup so a bad setting stops the app instead of giving wrong results. */
@Validated
@ConfigurationProperties("app")
public record AppProperties(
		@Valid @NotNull Ingest ingest,
		@Valid @NotNull Priority priority,
		@Valid @NotNull OptOut optOut,
		@Valid @NotNull Claims claims,
		@Valid @NotNull Worklist worklist,
		@Valid @NotNull Security security,
		@Valid @NotEmpty List<MeasureDefinition> measures,
		@NotNull List<Set<String>> nicknames) {

	public Optional<MeasureDefinition> measure(String code) {
		return measures.stream().filter(measure -> measure.code().equals(code)).findFirst();
	}

	// max-rows is capped because every row can hold advisory locks in shared Postgres memory.
	public record Ingest(
			@Min(1) @Max(1000) int maxRows,
			@NotNull DataSize maxBody,
			@Min(1) int maxParallel,
			@NotNull Duration lockTimeout,
			@Min(1) int transactionTimeoutSeconds,
			@Min(0) @Max(10) int deadlockRetries,
			@Min(1) int retryAfterSeconds) {
	}

	public record Priority(
			@Min(1) int maxWeeks,
			@Min(0) int neverContactedWeeks,
			@NotNull @PositiveOrZero BigDecimal missingRiskScore) {
	}

	public record OptOut(@NotEmpty Set<String> optedOutValues, @NotEmpty Set<String> optedInValues) {
	}

	public record Claims(@NotEmpty Set<String> closingNotes) {
	}

	public record Worklist(@Min(1) int defaultSize, @Min(1) int maxSize) {
	}

	public record Security(@Valid @NotEmpty List<ApiKey> apiKeys, @NotNull Set<String> publicPaths) {
	}

	public record ApiKey(@NotBlank String tenant, @NotBlank @Size(min = 16) String key) {

		@Override
		public String toString() {
			return "ApiKey[tenant=" + tenant + "]";
		}
	}
}
