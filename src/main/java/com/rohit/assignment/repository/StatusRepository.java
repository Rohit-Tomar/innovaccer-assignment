package com.rohit.assignment.repository;

import java.util.Map;

import com.rohit.assignment.dto.response.StatusResponse;

public interface StatusRepository {

	StatusResponse.Counts counts(String tenantId);

	Map<String, Long> dataFlags(String tenantId);
}
