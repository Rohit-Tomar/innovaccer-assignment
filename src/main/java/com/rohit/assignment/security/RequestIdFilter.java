package com.rohit.assignment.security;

import java.io.IOException;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Puts one ID on every log line of a request. We always create it: an ID sent by a caller could contain PHI. */
@Component
@Order(10)
public class RequestIdFilter extends OncePerRequestFilter {

	private static final String NAME = "requestId";

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String id = UUID.randomUUID().toString();
		response.setHeader("X-Request-Id", id);
		try (MDC.MDCCloseable ignored = MDC.putCloseable(NAME, id)) {
			chain.doFilter(request, response);
		}
	}
}
