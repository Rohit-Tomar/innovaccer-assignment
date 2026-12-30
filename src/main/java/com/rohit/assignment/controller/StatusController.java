package com.rohit.assignment.controller;

import com.rohit.assignment.dto.response.GeneralResponse;
import com.rohit.assignment.dto.response.StatusResponse;
import com.rohit.assignment.security.ApiKeyFilter;
import com.rohit.assignment.service.StatusService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StatusController {

	private final StatusService status;

	public StatusController(StatusService status) {
		this.status = status;
	}

	@GetMapping("/v1/status")
	public GeneralResponse<StatusResponse> status(@RequestAttribute(ApiKeyFilter.TENANT) String tenantId) {
		return GeneralResponse.success("Current status", status.status(tenantId));
	}
}
