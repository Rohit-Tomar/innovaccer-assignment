package com.rohit.assignment.service;

import com.rohit.assignment.dto.request.WorklistSearchRequest;
import com.rohit.assignment.model.WorklistPage;

public interface WorklistService {

	WorklistPage search(String tenantId, WorklistSearchRequest request);
}
