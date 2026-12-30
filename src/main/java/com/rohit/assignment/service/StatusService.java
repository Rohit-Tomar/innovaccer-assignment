package com.rohit.assignment.service;

import com.rohit.assignment.dto.response.StatusResponse;

public interface StatusService {

	StatusResponse status(String tenantId);
}
