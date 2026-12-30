package com.rohit.assignment.matching;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.rohit.assignment.config.AppProperties;

import org.springframework.stereotype.Component;

/** Knows which first names can belong to one person. The groups come from nicknames.yml. */
@Component
public class NicknameDictionary {

	private final Map<String, Set<Integer>> groupsByName = new HashMap<>();

	public NicknameDictionary(AppProperties properties) {
		List<Set<String>> groups = properties.nicknames();
		for (int i = 0; i < groups.size(); i++) {
			for (String name : groups.get(i)) {
				groupsByName.computeIfAbsent(PersonKeyFactory.normalizeName(name), key -> new HashSet<>()).add(i);
			}
		}
	}

	public boolean compatible(String first, String second) {
		String a = PersonKeyFactory.normalizeName(first);
		String b = PersonKeyFactory.normalizeName(second);
		if (a.isEmpty() || b.isEmpty()) {
			return false;
		}
		Set<Integer> groupsOfB = groupsByName.getOrDefault(b, Set.of());
		return a.equals(b) || groupsByName.getOrDefault(a, Set.of()).stream().anyMatch(groupsOfB::contains);
	}
}
