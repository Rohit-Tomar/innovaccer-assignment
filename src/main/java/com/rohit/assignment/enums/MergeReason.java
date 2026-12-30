package com.rohit.assignment.enums;

/** Why a merge decision was made. The names are stored in the merge_audit table, so do not rename them. */
public enum MergeReason {
	NO_LONGER_MATCHES, PERSON_KEY_NAME_AND_SAME_CALL, PERSON_KEY_AND_NAME_ONLY
}
