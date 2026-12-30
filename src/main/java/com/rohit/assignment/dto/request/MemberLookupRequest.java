package com.rohit.assignment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The ID is in the body, so it never appears in a URL or an access log. */
public record MemberLookupRequest(@NotBlank @Size(max = 64) String memberId) {

	@Override
	public String toString() {
		return "MemberLookupRequest[hidden]";
	}
}
