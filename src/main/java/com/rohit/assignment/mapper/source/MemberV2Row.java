package com.rohit.assignment.mapper.source;

import tools.jackson.databind.JsonNode;

/**
 * A member row of the v2 export, with its nested fields already looked up. A missing field is null, also when a whole
 * group such as "consent" is missing or is not an object.
 */
public record MemberV2Row(
		JsonNode memberRef,
		JsonNode givenName,
		JsonNode familyName,
		JsonNode sex,
		JsonNode birthYear,
		JsonNode lang,
		JsonNode phone,
		JsonNode assignedCm,
		JsonNode riskScore,
		JsonNode gaps,
		JsonNode lastContactAt,
		JsonNode lastContactOutcome,
		JsonNode outreachConsent,
		JsonNode deceasedOn,
		JsonNode sourceUpdatedAt) {

	public static MemberV2Row of(JsonNode raw) {
		return new MemberV2Row(
				find(raw, "/member_ref"),
				find(raw, "/name/given"),
				find(raw, "/name/family"),
				find(raw, "/sex"),
				find(raw, "/birth_year"),
				find(raw, "/lang"),
				find(raw, "/contact/phone_e164"),
				find(raw, "/assigned_cm"),
				find(raw, "/risk/score"),
				find(raw, "/gaps"),
				find(raw, "/last_contact/at"),
				find(raw, "/last_contact/outcome"),
				find(raw, "/consent/outreach"),
				find(raw, "/deceased_on"),
				find(raw, "/meta/source_updated_at"));
	}

	private static JsonNode find(JsonNode raw, String path) {
		JsonNode field = raw.at(path);
		return field.isMissingNode() ? null : field;
	}

	@Override
	public String toString() {
		return "MemberV2Row[hidden]";
	}
}
