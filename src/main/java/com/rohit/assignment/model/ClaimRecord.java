package com.rohit.assignment.model;

import java.time.LocalDate;

public record ClaimRecord(String memberId, String code, LocalDate serviceDate, LocalDate receivedDate, String note) {

	@Override
	public String toString() {
		return "ClaimRecord[hidden]";
	}
}
