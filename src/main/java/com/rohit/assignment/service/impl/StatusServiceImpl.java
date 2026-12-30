package com.rohit.assignment.service.impl;

import java.util.List;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.dto.response.StatusResponse;
import com.rohit.assignment.mapper.response.IngestRunResponseMapper;
import com.rohit.assignment.model.DeadLetter;
import com.rohit.assignment.repository.DeadLetterRepository;
import com.rohit.assignment.repository.IngestRunRepository;
import com.rohit.assignment.repository.StatusRepository;
import com.rohit.assignment.service.StatusService;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StatusServiceImpl implements StatusService {

	private final StatusRepository status;
	private final IngestRunRepository runs;
	private final IngestRunResponseMapper mapper;
	private final DeadLetterRepository deadLetters;
	private final AppProperties properties;

	@Override
	public StatusResponse status(String tenantId) {
		return new StatusResponse(tenantId, status.counts(tenantId), status.dataFlags(tenantId),
				runs.findLatest(tenantId).map(mapper::toLastIngest).orElse(null));
	}

	@Override
	public List<DeadLetter> deadLetters(String tenantId) {
		return deadLetters.findLatest(tenantId, properties.ingest().deadLetterListSize());
	}
}
