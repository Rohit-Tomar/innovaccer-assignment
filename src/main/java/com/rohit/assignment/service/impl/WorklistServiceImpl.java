package com.rohit.assignment.service.impl;

import java.time.Clock;
import java.util.Locale;
import java.util.Optional;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.dto.request.WorklistSearchRequest;
import com.rohit.assignment.enums.ErrorCode;
import com.rohit.assignment.exception.errors.InvalidRequestException;
import com.rohit.assignment.model.WorklistFilter;
import com.rohit.assignment.model.WorklistPage;
import com.rohit.assignment.repository.WorklistRepository;
import com.rohit.assignment.service.WorklistService;
import com.rohit.assignment.util.TextUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WorklistServiceImpl implements WorklistService {

	private static final int FIRST_PAGE = 0;

	private final WorklistRepository worklist;
	private final AppProperties properties;
	private final Clock clock;

	@Override
	public WorklistPage search(String tenantId, WorklistSearchRequest request) {
		WorklistFilter filter = toFilter(request);
		validateMeasure(filter.measure());
		validateSize(filter.size());
		return worklist.findRanked(tenantId, filter, clock.instant());
	}

	// Text is cleaned the same way as during ingest, so "Engström" matches however the caller typed the "ö".
	private WorklistFilter toFilter(WorklistSearchRequest request) {
		return new WorklistFilter(
				TextUtils.clean(request.careManager()).orElse(null),
				TextUtils.clean(request.measure()).map(measure -> measure.toUpperCase(Locale.ROOT)).orElse(null),
				TextUtils.clean(request.language()).map(language -> language.toLowerCase(Locale.ROOT)).orElse(null),
				Optional.ofNullable(request.page()).orElse(FIRST_PAGE),
				Optional.ofNullable(request.size()).orElse(properties.worklist().defaultSize()));
	}

	private void validateMeasure(String measure) {
		if (measure != null && properties.measure(measure).isEmpty()) {
			throw new InvalidRequestException(ErrorCode.UNKNOWN_MEASURE, "measure");
		}
	}

	private void validateSize(int size) {
		if (size > properties.worklist().maxSize()) {
			throw new InvalidRequestException(ErrorCode.PAGE_SIZE_TOO_LARGE, "size");
		}
	}
}
