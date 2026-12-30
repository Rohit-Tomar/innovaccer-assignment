package com.rohit.assignment.service;

import java.util.List;

import com.rohit.assignment.dto.response.StatusResponse;
import com.rohit.assignment.model.DeadLetter;

public interface StatusService {

	StatusResponse status(String tenantId);

	/** Source rows that were set aside and need a human to look at them. */
	List<DeadLetter> deadLetters(String tenantId);
}
