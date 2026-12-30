package com.rohit.assignment.support;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Builds made-up rows in the v1 export format. */
public final class Members {

	public static final JsonMapper JSON = JsonMapper.builder()
			.enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();

	private Members() {
	}

	/** A valid member; pass field, value pairs to change it. */
	public static Map<String, Object> member(String id, Object... changes) {
		Map<String, Object> row = new LinkedHashMap<>();
		row.put("member_id", id);
		row.put("first_name", "Testa");
		row.put("last_name", "Sample" + id.replaceAll("[^A-Za-z0-9]", ""));
		row.put("sex", "F");
		row.put("birth_year", 1960);
		row.put("preferred_language", "en");
		row.put("phone", "(555) 555-0100");
		row.put("care_manager", "Manager A.");
		row.put("risk_score", 2.0);
		row.put("open_gaps", List.of("GSD"));
		row.put("last_contact_at", "2026-12-01T10:00:00Z");
		row.put("last_contact_outcome", "voicemail");
		row.put("outreach_opt_out", "N");
		row.put("deceased_date", null);
		return with(row, changes);
	}

	/** The same made-up member in the v2 export format; pass field, value pairs to change it. */
	public static Map<String, Object> memberV2(String id, String updatedAt, Object... changes) {
		Map<String, Object> row = new LinkedHashMap<>();
		row.put("member_ref", id);
		row.put("name", Map.of("given", "Testa", "family", "Sample" + id.replaceAll("[^A-Za-z0-9]", "")));
		row.put("sex", "F");
		row.put("birth_year", 1960);
		row.put("lang", "en");
		row.put("contact", Map.of("phone_e164", "+15555550100"));
		row.put("assigned_cm", "Manager A.");
		row.put("risk", Map.of("score", 2.0));
		row.put("gaps", List.of(gap("GSD", "open")));
		row.put("last_contact", Map.of("at", "2026-12-01T10:00:00Z", "outcome", "left_voicemail"));
		row.put("consent", Map.of("outreach", "granted"));
		row.put("deceased_on", null);
		row.put("meta", Map.of("source_updated_at", updatedAt, "schema_version", 2));
		return with(row, changes);
	}

	public static Map<String, Object> gap(String measure, String status) {
		return Map.of("measure", measure, "status", status);
	}

	public static Map<String, Object> claim(String id, String code, String serviceDate, String note) {
		return with(new LinkedHashMap<>(), "member_id", id, "code", code, "service_date", serviceDate, "received_date",
				"2026-12-25", "note", note);
	}

	public static Map<String, Object> with(Map<String, Object> row, Object... changes) {
		for (int i = 0; i < changes.length; i += 2) {
			row.put((String) changes[i], changes[i + 1]);
		}
		return row;
	}

	public static JsonNode json(Object value) {
		return JSON.valueToTree(value);
	}
}
