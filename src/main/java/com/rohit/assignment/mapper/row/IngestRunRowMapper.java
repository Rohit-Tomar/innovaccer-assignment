package com.rohit.assignment.mapper.row;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.rohit.assignment.model.IngestRun;
import com.rohit.assignment.model.SourceType;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

@Component
public class IngestRunRowMapper implements RowMapper<IngestRun> {

	@Override
	public IngestRun mapRow(ResultSet row, int rowNumber) throws SQLException {
		return new IngestRun(row.getObject("run_id", UUID.class), SourceType.valueOf(row.getString("source")),
				IngestRun.Status.valueOf(row.getString("status")), row.getInt("received"), row.getInt("inserted"),
				row.getInt("refreshed"), row.getInt("unchanged"), row.getInt("rejected"), row.getString("error_type"),
				row.getObject("finished_at", OffsetDateTime.class).toInstant());
	}
}
