package com.rohit.assignment.mapper.source;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.enums.ErrorCode;
import com.rohit.assignment.exception.errors.InvalidRequestException;
import com.rohit.assignment.model.ClaimRecord;
import com.rohit.assignment.model.MemberRecord;

import org.springframework.stereotype.Component;

/** Finds the mapper for a source and version. A new version only needs a new RecordMapper bean. */
@Component
public class MapperRegistry {

	private record Key(SourceType source, String version) {
	}

	private final Map<Key, RecordMapper<?>> mappers = new HashMap<>();

	public MapperRegistry(List<RecordMapper<?>> all) {
		for (RecordMapper<?> mapper : all) {
			if (mappers.putIfAbsent(new Key(mapper.source(), mapper.version()), mapper) != null) {
				throw new IllegalStateException("Two mappers for " + mapper.source() + " " + mapper.version());
			}
		}
	}

	public RecordMapper<?> get(SourceType source, String version) {
		RecordMapper<?> mapper = mappers.get(new Key(source, version));
		if (mapper == null) {
			throw new InvalidRequestException(ErrorCode.UNKNOWN_SCHEMA_VERSION, "schemaVersion");
		}
		return mapper;
	}

	@SuppressWarnings("unchecked")
	public RecordMapper<MemberRecord> members(String version) {
		return (RecordMapper<MemberRecord>) get(SourceType.MEMBERS, version);
	}

	@SuppressWarnings("unchecked")
	public RecordMapper<ClaimRecord> claims(String version) {
		return (RecordMapper<ClaimRecord>) get(SourceType.CLAIMS, version);
	}
}
