package com.rohit.assignment.controller;

import java.util.Optional;

import com.rohit.assignment.auth.CurrentTenant;
import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.dto.request.ClaimFeedRequest;
import com.rohit.assignment.dto.request.MemberPageRequest;
import com.rohit.assignment.dto.response.GeneralResponse;
import com.rohit.assignment.dto.response.IngestResult;
import com.rohit.assignment.enums.SourceType;
import com.rohit.assignment.mapper.response.IngestRunResponseMapper;
import com.rohit.assignment.model.IngestBatch;
import com.rohit.assignment.service.IngestionService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/v1/ingestions")
public class IngestionController {

	private final IngestionService ingestion;
	private final IngestRunResponseMapper mapper;
	private final AppProperties properties;

	@PostMapping("/members")
	public GeneralResponse<IngestResult> members(@CurrentTenant String tenantId,
			@RequestParam(required = false) String schemaVersion, @Valid @RequestBody MemberPageRequest page) {
		return ingest(tenantId, new IngestBatch(SourceType.MEMBERS, versionOrDefault(schemaVersion),
				page.snapshotDate(), page.data()));
	}

	@PostMapping("/claims")
	public GeneralResponse<IngestResult> claims(@CurrentTenant String tenantId,
			@RequestParam(required = false) String schemaVersion, @Valid @RequestBody ClaimFeedRequest feed) {
		return ingest(tenantId, new IngestBatch(SourceType.CLAIMS, versionOrDefault(schemaVersion), null, feed.data()));
	}

	private GeneralResponse<IngestResult> ingest(String tenantId, IngestBatch batch) {
		return GeneralResponse.success("Page ingested", mapper.toResult(ingestion.ingest(tenantId, batch)));
	}

	private String versionOrDefault(String schemaVersion) {
		return Optional.ofNullable(schemaVersion)
				.filter(version -> !version.isEmpty())
				.orElse(properties.ingest().defaultSchemaVersion());
	}
}
