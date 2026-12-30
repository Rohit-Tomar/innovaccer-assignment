package com.rohit.assignment.config;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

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
		@Valid @NotNull OptOut consent,
		@Valid @NotNull Claims claims,
		@Valid @NotNull Worklist worklist,
		@Valid @NotNull Member member,
		@Valid @NotNull Matching matching,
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
			@Min(1) int retryAfterSeconds,
			@Min(1) int batchSize,
			@NotBlank String defaultSchemaVersion,
			@NotEmpty Set<String> memberSchemaVersions,
			@Min(1) @Max(1000) int deadLetterListSize) {
	}

	public record Priority(
			@Min(1) int maxWeeks,
			@Min(0) int neverContactedWeeks,
			@NotNull @PositiveOrZero BigDecimal missingRiskScore) {
	}

	/** The words that mean yes and no. v1 (optOut) and v2 (consent) use different ones. */
	public record OptOut(@NotEmpty Set<String> optedOutValues, @NotEmpty Set<String> optedInValues) {
	}

	public record Claims(@NotEmpty Set<String> closingNotes) {
	}

	public record Worklist(@Min(1) int defaultSize, @Min(1) int maxSize) {
	}

	/**
	 * What counts as a believable value in a member row.
	 *
	 * @param outcomeAliases new names of a call outcome, mapped to the name our API already uses
	 */
	public record Member(@NotNull @PositiveOrZero BigDecimal maxRiskScore, @Min(1800) int minBirthYear, @Min(1800) int maxBirthYear,
			@NotNull Map<String, String> outcomeAliases) {
	}

	/** Phone numbers are compared by this many digits, without the country code. */
	public record Matching(@Min(1) int phoneDigits, @NotNull String phoneCountryCode) {
	}
}
