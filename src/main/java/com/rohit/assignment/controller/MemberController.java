package com.rohit.assignment.controller;

import com.rohit.assignment.auth.CurrentTenant;
import com.rohit.assignment.dto.request.MemberLookupRequest;
import com.rohit.assignment.dto.response.GeneralResponse;
import com.rohit.assignment.dto.response.MemberResponse;
import com.rohit.assignment.mapper.response.MemberResponseMapper;
import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.service.MemberService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class MemberController {

	private final MemberService members;
	private final MemberResponseMapper mapper;

	@PostMapping("/v1/members/lookup")
	public GeneralResponse<MemberResponse> lookup(@CurrentTenant String tenantId,
			@Valid @RequestBody MemberLookupRequest request) {
		GoldenRecord member = members.find(tenantId, request.memberId().strip());
		return GeneralResponse.success("Member found", mapper.toResponse(member));
	}
}
