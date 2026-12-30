package com.rohit.assignment.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.enums.DoNotContactReason;

/** The one trusted record of a real person. */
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
		List<String> openGaps,
		List<String> closedGaps,
		List<String> unknownGaps,
		Instant lastContactAt,
		String lastContactOutcome,
		boolean optedOut,
		boolean deceased,
		LocalDate deceasedDate,
		Set<DoNotContactReason> doNotContactReasons,
		Set<DataFlag> dataFlags,
		LocalDate snapshotDate) {

	public boolean doNotContact() {
		return !doNotContactReasons.isEmpty();
	}

	@Override
	public String toString() {
		return "GoldenRecord[hidden]";
	}

	/** Filled step by step: each merge rule sets only its own fields. */
	public static final class Builder {

		private final List<String> memberIds;
		private final LocalDate snapshotDate;
		private final Set<DoNotContactReason> doNotContactReasons = EnumSet.noneOf(DoNotContactReason.class);
		private final Set<DataFlag> dataFlags = EnumSet.noneOf(DataFlag.class);
		private String firstName;
		private String lastName;
		private String sex;
		private Integer birthYear;
		private String preferredLanguage;
		private String phone;
		private String careManager;
		private BigDecimal riskScore;
		private Instant lastContactAt;
		private String lastContactOutcome;
		private List<String> openGaps = List.of();
		private List<String> closedGaps = List.of();
		private List<String> unknownGaps = List.of();
		private boolean optedOut;
		private boolean deceased;
		private LocalDate deceasedDate;

		public Builder(Collection<String> memberIds, LocalDate snapshotDate) {
			this.memberIds = memberIds.stream().sorted().toList();
			this.snapshotDate = snapshotDate;
		}

		public Builder name(String firstName, String lastName) {
			this.firstName = firstName;
			this.lastName = lastName;
			return this;
		}

		public Builder demographics(String sex, Integer birthYear, String preferredLanguage, String phone) {
			this.sex = sex;
			this.birthYear = birthYear;
			this.preferredLanguage = preferredLanguage;
			this.phone = phone;
			return this;
		}

		public Builder care(String careManager, BigDecimal riskScore) {
			this.careManager = careManager;
			this.riskScore = riskScore;
			return this;
		}

		public Builder lastContact(Instant at, String outcome) {
			this.lastContactAt = at;
			this.lastContactOutcome = outcome;
			return this;
		}

		public Builder gaps(Collection<String> open, Collection<String> closed, Collection<String> unknown) {
			this.openGaps = List.copyOf(open);
			this.closedGaps = List.copyOf(closed);
			this.unknownGaps = List.copyOf(unknown);
			return this;
		}

		public Builder optedOut(boolean optedOut) {
			this.optedOut = optedOut;
			return this;
		}

		public Builder deceased(boolean deceased, LocalDate date) {
			this.deceased = deceased;
			this.deceasedDate = date;
			return this;
		}

		public Builder block(DoNotContactReason reason) {
			doNotContactReasons.add(reason);
			return this;
		}

		public Builder flag(DataFlag flag) {
			dataFlags.add(flag);
			return this;
		}

		public GoldenRecord build() {
			return new GoldenRecord(memberIds.get(0), memberIds, firstName, lastName, sex, birthYear, preferredLanguage,
					phone, careManager, riskScore, openGaps, closedGaps, unknownGaps, lastContactAt, lastContactOutcome,
					optedOut, deceased, deceasedDate, Set.copyOf(doNotContactReasons), Set.copyOf(dataFlags), snapshotDate);
		}
	}
}
