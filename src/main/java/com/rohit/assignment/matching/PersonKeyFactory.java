package com.rohit.assignment.matching;

import java.util.Optional;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.model.PersonKey;
import com.rohit.assignment.util.HashUtils;
import com.rohit.assignment.util.TextUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** The only place a person key is made, so matching and locking can never disagree. */
@Component
@RequiredArgsConstructor
public class PersonKeyFactory {

	private final AppProperties properties;

	/** No key when a part is missing. Otherwise everyone with a blank phone would look like one person. */
	public Optional<PersonKey> create(MemberHistory member) {
		String lastName = TextUtils.normalizeName(member.best(MemberRecord::lastName));
		Integer birthYear = member.best(MemberRecord::birthYear);
		String phone = normalizePhone(member.best(MemberRecord::phone));
		if (lastName.isEmpty() || birthYear == null || phone.length() < properties.matching().phoneDigits()) {
			return Optional.empty();
		}
		// Saved keys depend on this exact text, so its format must not change.
		return Optional.of(new PersonKey(HashUtils.sha256Hex(lastName + '|' + birthYear + '|' + phone)));
	}

	/** Digits only, without the country code: "+1 (555) 555-0100" and "555-555-0100" are equal. */
	private String normalizePhone(String phone) {
		String digits = phone == null ? "" : phone.replaceAll("\\D", "");
		String countryCode = properties.matching().phoneCountryCode();
		boolean hasCountryCode = digits.length() == countryCode.length() + properties.matching().phoneDigits()
				&& digits.startsWith(countryCode);
		return hasCountryCode ? digits.substring(countryCode.length()) : digits;
	}
}
