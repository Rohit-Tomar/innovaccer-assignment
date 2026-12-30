package com.rohit.assignment.mapper.row;

import static com.rohit.assignment.util.JdbcUtils.readInstant;
import static com.rohit.assignment.util.JdbcUtils.readTextArray;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.rohit.assignment.enums.DataFlag;
import com.rohit.assignment.enums.DoNotContactReason;
import com.rohit.assignment.model.GoldenRecord;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

@Component
public class GoldenRecordRowMapper implements RowMapper<GoldenRecord> {

	@Override
	public GoldenRecord mapRow(ResultSet row, int rowNumber) throws SQLException {
		return new GoldenRecord(
				row.getString("primary_member_id"),
				readTextArray(row, "member_ids"),
				row.getString("first_name"),
				row.getString("last_name"),
				row.getString("sex"),
				row.getObject("birth_year", Integer.class),
				row.getString("preferred_language"),
				row.getString("phone"),
				row.getString("care_manager"),
				row.getBigDecimal("risk_score"),
				readTextArray(row, "open_gaps"),
				readTextArray(row, "closed_gaps"),
				readTextArray(row, "unknown_gaps"),
				readInstant(row, "last_contact_at"),
				row.getString("last_contact_outcome"),
				row.getBoolean("opted_out"),
				row.getBoolean("deceased"),
				row.getObject("deceased_date", LocalDate.class),
				toSet(readTextArray(row, "do_not_contact_reasons"), DoNotContactReason::valueOf),
				toSet(readTextArray(row, "data_flags"), DataFlag::valueOf),
				row.getObject("snapshot_date", LocalDate.class));
	}

	private static <T> Set<T> toSet(List<String> names, Function<String, T> parser) {
		return names.stream().map(parser).collect(Collectors.toUnmodifiableSet());
	}
}
