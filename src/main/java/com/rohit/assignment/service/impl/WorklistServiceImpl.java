package com.rohit.assignment.service.impl;

import java.text.Normalizer;
import java.time.Clock;
import java.util.Locale;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.dto.request.WorklistSearchRequest;
import com.rohit.assignment.enums.ErrorCode;
import com.rohit.assignment.exception.errors.InvalidRequestException;
import com.rohit.assignment.model.WorklistFilter;
import com.rohit.assignment.model.WorklistPage;
import com.rohit.assignment.repository.WorklistRepository;
import com.rohit.assignment.service.WorklistService;

import org.springframework.stereotype.Service;

@Service
public class WorklistServiceImpl implements WorklistService {

	private final WorklistRepository worklist;
	private final AppProperties properties;
	private final Clock clock;

	public WorklistServiceImpl(WorklistRepository worklist, AppProperties properties, Clock clock) {
		this.worklist = worklist;
		this.properties = properties;
		this.clock = clock;
	}

	public WorklistPage search(String tenantId, WorklistSearchRequest request) {
		String measure = clean(request.measure());
		if (measure != null && properties.measure(measure.toUpperCase(Locale.ROOT)).isEmpty()) {
			throw new InvalidRequestException(ErrorCode.UNKNOWN_MEASURE, "measure");
		}
		int size = request.size() == null ? properties.worklist().defaultSize() : request.size();
		if (size > properties.worklist().maxSize()) {
			throw new InvalidRequestException(ErrorCode.PAGE_SIZE_TOO_LARGE, "size");
		}
		String language = clean(request.language());
		WorklistFilter filter = new WorklistFilter(clean(request.careManager()),
				measure == null ? null : measure.toUpperCase(Locale.ROOT),
				language == null ? null : language.toLowerCase(Locale.ROOT),
				request.page() == null ? 0 : request.page(), size);
		return worklist.findRanked(tenantId, filter, clock.instant());
	}

	// Same normalization as ingest, so "Engström" matches however the caller typed the "ö".
	private static String clean(String text) {
		return text == null || text.isBlank() ? null : Normalizer.normalize(text, Normalizer.Form.NFC).strip();
	}
}
