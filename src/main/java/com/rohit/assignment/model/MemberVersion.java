package com.rohit.assignment.model;

import java.time.LocalDate;

/** A member row together with when it was exported and its content hash. */
public record MemberVersion(MemberRecord member, LocalDate snapshotDate, String contentHash) {
}
