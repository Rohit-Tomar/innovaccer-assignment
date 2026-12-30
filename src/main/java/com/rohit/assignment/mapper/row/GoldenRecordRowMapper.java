package com.rohit.assignment.mapper.row;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.enums.DoNotContactReason;
import com.rohit.assignment.model.GoldenRecord;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

@Component
public class GoldenRecordRowMapper implements RowMapper<GoldenRecord> {

	@Override
	public GoldenRecord mapRow(ResultSet row, int rowNumber) throws SQLException {
		Set<DoNotContactReason> reasons = list(row, "do_not_contact_reasons").stream().map(DoNotContactReason::valueOf)
				.collect(Collectors.toUnmodifiableSet());
		Set<DataFlag> flags = list(row, "data_flags").stream().map(DataFlag::valueOf)
				.collect(Collectors.toUnmodifiableSet());
		OffsetDateTime lastContact = row.getObject("last_contact_at", OffsetDateTime.class);
		Instant lastContactAt = lastContact == null ? null : lastContact.toInstant();
		return new GoldenRecord(row.getString("primary_member_id"), list(row, "member_ids"), row.getString("first_name"),
				row.getString("last_name"), row.getString("sex"), row.getObject("birth_year", Integer.class),
				row.getString("preferred_language"), row.getString("phone"), row.getString("care_manager"),
				row.getBigDecimal("risk_score"), list(row, "open_gaps"), list(row, "closed_gaps"),
				list(row, "unknown_gaps"), lastContactAt, row.getString("last_contact_outcome"),
				row.getBoolean("opted_out"), row.getBoolean("deceased"), row.getObject("deceased_date", LocalDate.class),
				reasons, flags, row.getObject("snapshot_date", LocalDate.class));
	}

	private static List<String> list(ResultSet row, String column) throws SQLException {
		Array array = row.getArray(column);
		return Stream.of((String[]) array.getArray()).toList();
	}
}
