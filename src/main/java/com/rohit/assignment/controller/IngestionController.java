package com.rohit.assignment.controller;

import com.rohit.assignment.dto.request.ClaimFeedRequest;
import com.rohit.assignment.dto.request.MemberPageRequest;
import com.rohit.assignment.dto.response.GeneralResponse;
import com.rohit.assignment.dto.response.IngestResult;
import com.rohit.assignment.model.IngestBatch;
import com.rohit.assignment.model.SourceType;
import com.rohit.assignment.security.ApiKeyFilter;
import com.rohit.assignment.service.IngestionCoordinator;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/ingestions")
public class IngestionController {

	private final IngestionCoordinator coordinator;

	public IngestionController(IngestionCoordinator coordinator) {
		this.coordinator = coordinator;
	}

	@PostMapping("/members")
	public GeneralResponse<IngestResult> members(@RequestAttribute(ApiKeyFilter.TENANT) String tenantId,
			@RequestParam(defaultValue = "v1") String schemaVersion, @Valid @RequestBody MemberPageRequest page) {
		return ingest(tenantId, new IngestBatch(SourceType.MEMBERS, schemaVersion, page.snapshotDate(), page.data()));
	}

	@PostMapping("/claims")
	public GeneralResponse<IngestResult> claims(@RequestAttribute(ApiKeyFilter.TENANT) String tenantId,
			@RequestParam(defaultValue = "v1") String schemaVersion, @Valid @RequestBody ClaimFeedRequest feed) {
		return ingest(tenantId, new IngestBatch(SourceType.CLAIMS, schemaVersion, null, feed.data()));
	}

	private GeneralResponse<IngestResult> ingest(String tenantId, IngestBatch batch) {
		return GeneralResponse.success("Page ingested", IngestResult.of(coordinator.ingest(tenantId, batch)));
	}
}
