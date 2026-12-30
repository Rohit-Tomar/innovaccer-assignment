package com.rohit.assignment.matching;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.util.TextUtils;

import org.springframework.stereotype.Component;

/** Knows which first names can belong to one person. The groups come from nicknames.yml. */
@Component
public class NicknameDictionary {

	private final List<Set<String>> groups;

	public NicknameDictionary(AppProperties properties) {
		this.groups = properties.nicknames().stream().map(NicknameDictionary::normalize).toList();
	}

	private static Set<String> normalize(Set<String> names) {
		return names.stream().map(TextUtils::normalizeName).collect(Collectors.toUnmodifiableSet());
	}

	/** True for equal names and for names in the same nickname group. A missing name fits nobody. */
	public boolean compatible(String first, String second) {
		String a = TextUtils.normalizeName(first);
		String b = TextUtils.normalizeName(second);
		if (a.isEmpty() || b.isEmpty()) {
			return false;
		}
		return a.equals(b) || groups.stream().anyMatch(group -> group.contains(a) && group.contains(b));
	}
}
