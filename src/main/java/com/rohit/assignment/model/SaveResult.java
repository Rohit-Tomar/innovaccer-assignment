package com.rohit.assignment.model;

import java.util.Set;

/** Member IDs of the rows that were new, and of known rows seen again in a later snapshot. */
public record SaveResult(int inserted, int refreshed, Set<String> changedMemberIds) {
}
