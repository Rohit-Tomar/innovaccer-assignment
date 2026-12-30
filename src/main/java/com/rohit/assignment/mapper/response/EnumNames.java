package com.rohit.assignment.mapper.response;

import java.util.Collection;
import java.util.List;

import lombok.experimental.UtilityClass;

/** Used by the MapStruct mappers: a set has no fixed order, so names are sorted to keep responses stable. */
@UtilityClass
class EnumNames {

	static List<String> sortedNames(Collection<? extends Enum<?>> values) {
		return values.stream().map(Enum::name).sorted().toList();
	}
}
