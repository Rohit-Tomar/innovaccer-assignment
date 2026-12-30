package com.rohit.assignment.mapper.source;

import java.util.Optional;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.enums.ErrorCode;
import com.rohit.assignment.exception.errors.InvalidRequestException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;

/** Decides which export version a page uses: the page itself says so from v2 on, and v1 pages say nothing. */
@Component
@RequiredArgsConstructor
public class SchemaVersionResolver {

	private final AppProperties properties;

	/**
	 * @param requested the optional schemaVersion parameter, such as "v2"
	 * @param inPage the optional version number inside the page, such as 2
	 */
	public String resolve(String requested, Integer inPage) {
		Optional<String> asked = Optional.ofNullable(requested).filter(version -> !version.isEmpty());
		Optional<String> stated = Optional.ofNullable(inPage).map(number -> "v" + number);
		if (asked.isPresent() && stated.isPresent() && !asked.equals(stated)) {
			throw new InvalidRequestException(ErrorCode.INVALID_FIELD, "schemaVersion");
		}
		return asked.or(() -> stated).orElse(properties.ingest().defaultSchemaVersion());
	}
}
