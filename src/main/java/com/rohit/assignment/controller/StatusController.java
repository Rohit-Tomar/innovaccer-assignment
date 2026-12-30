package com.rohit.assignment.controller;

import java.util.List;

import com.rohit.assignment.auth.CurrentTenant;
import com.rohit.assignment.dto.response.GeneralResponse;
import com.rohit.assignment.dto.response.StatusResponse;
import com.rohit.assignment.model.DeadLetter;
import com.rohit.assignment.service.StatusService;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class StatusController {

	private final StatusService status;

	@GetMapping("/v1/status")
	public GeneralResponse<StatusResponse> status(@CurrentTenant String tenantId) {
		return GeneralResponse.success("Current status", status.status(tenantId));
	}

	@GetMapping("/v1/dead-letters")
	public GeneralResponse<List<DeadLetter>> deadLetters(@CurrentTenant String tenantId) {
		return GeneralResponse.success("Rows set aside, newest first", status.deadLetters(tenantId));
	}
}
