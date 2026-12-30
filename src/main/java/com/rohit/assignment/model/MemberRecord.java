package com.rohit.assignment.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.enums.OptOutStatus;

/** One cleaned member row. A null field means the source left it blank. Only v2 sends closedGaps and sourceUpdatedAt. */
@lombok.Builder(builderClassName = "Builder")
public record MemberRecord(
		String memberId,
		String firstName,
		String lastName,
		String sex,
		Integer birthYear,
		String preferredLanguage,
		String phone,
		String careManager,
		BigDecimal riskScore,
		List<String> openGaps,
		List<String> closedGaps,
		Instant lastContactAt,
		String lastContactOutcome,
		OptOutStatus optOut,
		boolean deceased,
		LocalDate deceasedDate,
		Instant sourceUpdatedAt,
		Set<DataFlag> flags) {

	/** How many optional fields are filled, used only to break ties. */
	public int completeness() {
		return (int) Stream.of(firstName, lastName, sex, birthYear, preferredLanguage, phone, careManager, riskScore,
				lastContactAt, lastContactOutcome, deceasedDate).filter(Objects::nonNull).count();
	}

	/** Hides PHI, so an accidental log line cannot leak it. */
	@Override
	public String toString() {
		return "MemberRecord[hidden]";
	}

	/** Lombok writes the rest of this class. */
	public static class Builder {

		/** Lombok would print every value here, and they are PHI. */
		@Override
		public String toString() {
			return "MemberRecord.Builder[hidden]";
		}
	}
}
