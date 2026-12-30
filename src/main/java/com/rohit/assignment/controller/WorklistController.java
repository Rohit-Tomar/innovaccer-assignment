package com.rohit.assignment.controller;

import com.rohit.assignment.dto.request.WorklistSearchRequest;
import com.rohit.assignment.dto.response.GeneralResponse;
import com.rohit.assignment.dto.response.WorklistResponse;
import com.rohit.assignment.mapper.response.WorklistResponseMapper;
import com.rohit.assignment.security.ApiKeyFilter;
import com.rohit.assignment.service.WorklistService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WorklistController {

	private final WorklistService worklist;
	private final WorklistResponseMapper mapper;

	public WorklistController(WorklistService worklist, WorklistResponseMapper mapper) {
		this.worklist = worklist;
		this.mapper = mapper;
	}

	@PostMapping("/v1/worklist/search")
	public GeneralResponse<WorklistResponse> search(@RequestAttribute(ApiKeyFilter.TENANT) String tenantId,
			@Valid @RequestBody WorklistSearchRequest request) {
		return GeneralResponse.success("Worklist ranked", mapper.toResponse(worklist.search(tenantId, request)));
	}
}
