package com.rohit.assignment.matching;

import static com.rohit.assignment.support.Members.json;
import static com.rohit.assignment.support.Members.member;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.rohit.assignment.mapper.source.MappingResult;
import com.rohit.assignment.mapper.source.MemberRecordFactory;
import com.rohit.assignment.mapper.source.impl.MemberV1MapperImpl;
import com.rohit.assignment.model.MemberHistory;
import com.rohit.assignment.model.MemberRecord;
import com.rohit.assignment.model.MemberVersion;
import com.rohit.assignment.support.Members;
import com.rohit.assignment.support.TestSettings;

import org.junit.jupiter.api.Test;

class PersonGrouperTest {

	private static final String CALL = "2026-11-13T23:23:00Z";

	private final MemberV1MapperImpl mapper = new MemberV1MapperImpl(Members.JSON, new MemberRecordFactory(TestSettings.load()), TestSettings.load());
	private final PersonKeyFactory keys = new PersonKeyFactory(TestSettings.load());
	private final PersonGrouper grouper = new PersonGrouper(new PersonMatcher(new NicknameDictionary(TestSettings.load())));

	private MemberHistory person(String id, String firstName, String lastContact, Object... changes) {
		var row = member(id, "first_name", firstName, "last_name", "Shared", "last_contact_at", lastContact);
		var mapped = (MappingResult.Valid<MemberRecord>) mapper.map(json(Members.with(row, changes)));
		return new MemberHistory(id, List.of(new MemberVersion(mapped.value(), LocalDate.of(2026, 12, 21), id)));
	}

	private List<List<String>> groups(MemberHistory... members) {
		List<MemberHistory> all = new ArrayList<>(List.of(members));
		List<List<String>> result = ids(all);
		Collections.reverse(all);
		assertThat(ids(all)).as("same result in any order").isEqualTo(result);
		return result;
	}

	private List<List<String>> ids(List<MemberHistory> members) {
		return grouper.group(members).stream().map(group -> List.copyOf(group.memberIds())).toList();
	}

	@Test
	void nicknameWithTheSameLoggedCallIsOnePerson() {
		assertThat(groups(person("A", "Margaret", CALL), person("B", "Peggy", "2026-11-13T17:23:00-06:00")))
				.containsExactly(List.of("A", "B"));
	}

	@Test
	void nicknameAloneIsOnlyFlagged() {
		var people = grouper.group(List.of(person("A", "Margaret", CALL), person("B", "Peggy", "2026-10-01T10:00:00Z")));
		assertThat(people).hasSize(2).allSatisfy(person -> assertThat(person.possibleDuplicateIds()).hasSize(1));
	}

	@Test
	void twoPeopleNeverContactedAreNotMerged() {
		assertThat(groups(person("A", "Margaret", null), person("B", "Peggy", null))).hasSize(2);
	}

	@Test
	void differentFirstNamesOnOnePhoneAreDifferentPeople() {
		var people = grouper.group(List.of(person("A", "Margaret", CALL), person("B", "Walter", CALL)));
		assertThat(people).hasSize(2).allSatisfy(person -> assertThat(person.possibleDuplicates()).isEmpty());
	}

	@Test
	void sexConflictGoesToReview() {
		assertThat(groups(person("A", "Alex", CALL), person("B", "Alejandro", CALL, "sex", "M"))).hasSize(2);
	}

	@Test
	void ambiguousNicknameMergesNobody() {
		assertThat(groups(person("A", "Alex", CALL), person("B", "Alejandro", CALL), person("C", "Alexander", CALL))).hasSize(3);
	}

	@Test
	void keyIgnoresAccentsAndSpacesButNotDigits() {
		var key = keys.create(person("A", "Ana", CALL, "last_name", "Engström"));
		assertThat(keys.create(person("A", "Ana", CALL, "last_name", " ENGSTROM "))).isEqualTo(key);
		assertThat(keys.create(person("A", "Ana", CALL, "last_name", "Engstrom2"))).isNotEqualTo(key);
	}

	@Test
	void missingPartGivesNoPersonKey() {
		assertThat(keys.create(person("A", "Ana", CALL))).isPresent();
		assertThat(keys.create(person("A", "Ana", CALL, "phone", " "))).isEmpty();
		assertThat(keys.create(person("A", "Ana", CALL, "last_name", null))).isEmpty();
		assertThat(keys.create(person("A", "Ana", CALL, "birth_year", null))).isEmpty();
		assertThat(keys.create(person("A", "Ana", CALL, "phone", "1-555-555-0100")))
				.isEqualTo(keys.create(person("A", "Ana", CALL)));
	}
}
