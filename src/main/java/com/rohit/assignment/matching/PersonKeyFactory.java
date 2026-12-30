package com.rohit.assignment.matching;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

import com.rohit.assignment.mapper.source.CanonicalJson;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.model.PersonKey;

import org.springframework.stereotype.Component;

/** The only place a person key is made, so matching and locking can never disagree. */
@Component
public class PersonKeyFactory {

	/** No key when a part is missing. Otherwise everyone with a blank phone would look like one person. */
	public Optional<PersonKey> create(MemberHistory member) {
		String lastName = normalizeName(member.best(MemberRecord::lastName));
		Integer birthYear = member.best(MemberRecord::birthYear);
		String phone = normalizePhone(member.best(MemberRecord::phone));
		if (lastName.isEmpty() || birthYear == null || phone.length() < 10) {
			return Optional.empty();
		}
		return Optional.of(new PersonKey(CanonicalJson.sha256(lastName + '|' + birthYear + '|' + phone)));
	}

	/** Lower case, no accents or punctuation: "Engström" and "engstrom" are equal. */
	static String normalizeName(String name) {
		if (name == null) {
			return "";
		}
		return Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("[^\\p{L}\\p{N}]", "").toLowerCase(Locale.ROOT);
	}

	private static String normalizePhone(String phone) {
		String digits = phone == null ? "" : phone.replaceAll("\\D", "");
		return digits.length() == 11 && digits.startsWith("1") ? digits.substring(1) : digits;
	}
}
