package com.rohit.assignment.controller;

import com.rohit.assignment.dto.request.MemberLookupRequest;
import com.rohit.assignment.dto.response.GeneralResponse;
import com.rohit.assignment.dto.response.MemberResponse;
import com.rohit.assignment.mapper.response.MemberResponseMapper;
import com.rohit.assignment.security.ApiKeyFilter;
import com.rohit.assignment.service.MemberService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MemberController {

	private final MemberService members;
	private final MemberResponseMapper mapper;

	public MemberController(MemberService members, MemberResponseMapper mapper) {
		this.members = members;
		this.mapper = mapper;
	}

	@PostMapping("/v1/members/lookup")
	public GeneralResponse<MemberResponse> lookup(@RequestAttribute(ApiKeyFilter.TENANT) String tenantId,
			@Valid @RequestBody MemberLookupRequest request) {
		return GeneralResponse.success("Member found", mapper.toResponse(members.find(tenantId, request.memberId().strip())));
	}
}
