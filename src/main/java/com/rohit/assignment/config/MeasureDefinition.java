package com.rohit.assignment.config;

import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import java.time.format.DateTimeFormatter;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** One quality measure. A new measure is a YAML entry, not a code change. */
public record MeasureDefinition(@NotBlank String code, @Valid @NotNull WindowStart windowStart, String expectedSex) {

	public boolean covers(LocalDate serviceDate, int measureYear) {
		LocalDate start = windowStart.inYear(measureYear);
		LocalDate end = LocalDate.of(measureYear, Month.DECEMBER, 31);
		return !serviceDate.isBefore(start) && !serviceDate.isAfter(end);
	}

	public record WindowStart(int yearOffset, @NotNull @Pattern(regexp = "(0[1-9]|1[0-2])-(0[1-9]|[12]\\d|3[01])") String monthDay) {

		private static final DateTimeFormatter MONTH_DAY = DateTimeFormatter.ofPattern("MM-dd");

		LocalDate inYear(int measureYear) {
			return MonthDay.parse(monthDay, MONTH_DAY).atYear(measureYear + yearOffset);
		}
	}
}
