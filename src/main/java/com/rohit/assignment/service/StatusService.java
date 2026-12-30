package com.rohit.assignment.service;

import com.rohit.assignment.dto.response.StatusResponse;
import com.rohit.assignment.repository.IngestRunRepository;
import com.rohit.assignment.repository.StatusRepository;

import org.springframework.stereotype.Service;

@Service
public class StatusService {

	private final StatusRepository status;
	private final IngestRunRepository runs;

	public StatusService(StatusRepository status, IngestRunRepository runs) {
		this.status = status;
		this.runs = runs;
	}

	public StatusResponse status(String tenantId) {
		return new StatusResponse(tenantId, status.counts(tenantId), status.dataFlags(tenantId),
				runs.findLatest(tenantId).map(StatusResponse.LastIngest::of).orElse(null));
	}
}
