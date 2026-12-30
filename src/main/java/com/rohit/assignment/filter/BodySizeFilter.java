package com.rohit.assignment.filter;

import java.io.IOException;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.exception.errors.PageTooLargeException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** Stops huge bodies early. The row limit alone is too late: it runs after the whole JSON is in memory. */
@Component
@Order(FilterOrder.BODY_SIZE)
@RequiredArgsConstructor
public class BodySizeFilter extends OncePerRequestFilter {

	private final AppProperties properties;
	@Qualifier("handlerExceptionResolver")
	private final HandlerExceptionResolver errors;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		long maxBytes = properties.ingest().maxBody().toBytes();
		if (request.getContentLengthLong() > maxBytes) {
			errors.resolveException(request, response, null, new PageTooLargeException());
			return;
		}
		// A chunked request has no Content-Length, so its bytes are also counted while they are read.
		chain.doFilter(new SizeLimitedRequest(request, maxBytes), response);
	}
}
