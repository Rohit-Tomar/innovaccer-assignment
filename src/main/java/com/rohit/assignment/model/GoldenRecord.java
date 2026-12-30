package com.rohit.assignment.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.enums.DoNotContactReason;

import lombok.Singular;

/** The one trusted record of a real person. */
@lombok.Builder(builderClassName = "Builder")
public record GoldenRecord(
		String primaryMemberId,
		List<String> memberIds,
		String firstName,
		String lastName,
		String sex,
		Integer birthYear,
		String preferredLanguage,
		String phone,
		String careManager,
		BigDecimal riskScore,
		@Singular List<String> openGaps,
		@Singular List<String> closedGaps,
		@Singular List<String> unknownGaps,
		Instant lastContactAt,
		String lastContactOutcome,
		boolean optedOut,
		boolean deceased,
		LocalDate deceasedDate,
		@Singular Set<DoNotContactReason> doNotContactReasons,
		@Singular Set<DataFlag> dataFlags,
		LocalDate snapshotDate) {

	public boolean doNotContact() {
		return !doNotContactReasons.isEmpty();
	}

	@Override
	public String toString() {
		return "GoldenRecord[hidden]";
	}

	/** Filled step by step: each merge rule sets only its own fields. Lombok writes the rest of this class. */
	public static class Builder {

		/** Lombok would print every value here, and they are PHI. */
		@Override
		public String toString() {
			return "GoldenRecord.Builder[hidden]";
		}
	}
}
