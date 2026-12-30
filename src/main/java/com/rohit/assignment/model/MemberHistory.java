package com.rohit.assignment.model;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.rohit.assignment.enums.OptOutStatus;

/** Every saved version of one member ID. */
public record MemberHistory(String memberId, List<MemberVersion> versions) {

	/**
	 * Newest contact wins, not arrival order. The later steps only break ties, and the hash makes the result the
	 * same on every run.
	 */
	public static final Comparator<MemberVersion> NEWEST_CONTACT_FIRST = Comparator
			.comparing((MemberVersion v) -> v.member().lastContactAt(), Comparator.nullsFirst(Comparator.<Instant>naturalOrder()))
			.thenComparing(MemberVersion::snapshotDate)
			.thenComparing(v -> v.member().completeness())
			.reversed()
			.thenComparing(MemberVersion::contentHash);

	/** Used for facts that are "as of" the export, such as open gaps. */
	public static final Comparator<MemberVersion> NEWEST_SOURCE_FIRST = Comparator
			.comparing(MemberVersion::sourceTime).reversed()
			.thenComparing(NEWEST_CONTACT_FIRST);

	/**
	 * Which row wins for contact details. The newer source time wins between v1 and v2. All v1 rows count as one source
	 * with the date of the newest v1 export, so among themselves the newest contact still wins.
	 */
	public static Comparator<MemberVersion> newestFirst(List<MemberVersion> versions) {
		Instant newestV1Export = versions.stream().filter(version -> !version.hasOwnTimestamp())
				.map(MemberVersion::sourceTime).max(Comparator.naturalOrder()).orElse(Instant.EPOCH);
		return Comparator
				.comparing((MemberVersion v) -> v.hasOwnTimestamp() ? v.sourceTime() : newestV1Export).reversed()
				.thenComparing(NEWEST_CONTACT_FIRST);
	}

	/** Walks from the best row down and takes the first filled value, so a blank never overwrites data. */
	public static <T> T best(List<MemberVersion> versions, Function<MemberRecord, T> field) {
		return versions.stream().sorted(newestFirst(versions))
				.map(version -> field.apply(version.member()))
				.filter(Objects::nonNull)
				.findFirst().orElse(null);
	}

	public <T> T best(Function<MemberRecord, T> field) {
		return best(versions, field);
	}

	public Set<Instant> contactTimes() {
		return versions.stream().map(v -> v.member().lastContactAt()).filter(Objects::nonNull).collect(Collectors.toSet());
	}

	/** Opted out, unclear opt-out, or deceased in any saved version. */
	public boolean blocked() {
		return versions.stream().map(MemberVersion::member).anyMatch(m -> m.deceased()
				|| m.optOut() == OptOutStatus.OPTED_OUT || m.optOut() == OptOutStatus.UNRECOGNISED);
	}

	@Override
	public String toString() {
		return "MemberHistory[hidden]";
	}
}
