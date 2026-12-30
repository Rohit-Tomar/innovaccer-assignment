package com.rohit.assignment.controller;

import com.rohit.assignment.auth.CurrentTenant;
import com.rohit.assignment.dto.request.WorklistSearchRequest;
import com.rohit.assignment.dto.response.GeneralResponse;
import com.rohit.assignment.dto.response.WorklistResponse;
import com.rohit.assignment.mapper.response.WorklistResponseMapper;
import com.rohit.assignment.model.WorklistPage;
import com.rohit.assignment.service.WorklistService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class WorklistController {

	private final WorklistService worklist;
	private final WorklistResponseMapper mapper;

	@PostMapping("/v1/worklist/search")
	public GeneralResponse<WorklistResponse> search(@CurrentTenant String tenantId,
			@Valid @RequestBody WorklistSearchRequest request) {
		WorklistPage page = worklist.search(tenantId, request);
		return GeneralResponse.success("Worklist ranked", mapper.toResponse(page));
	}
}
