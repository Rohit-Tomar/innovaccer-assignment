package com.rohit.assignment.auth;

import java.io.IOException;
import java.util.Optional;

import com.rohit.assignment.exception.errors.UnauthorizedException;
import com.rohit.assignment.filter.FilterOrder;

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

/** Only authenticates. The tenant always comes from the key; a caller can never choose it. */
@Component
@Order(FilterOrder.API_KEY)
@RequiredArgsConstructor
public class ApiKeyFilter extends OncePerRequestFilter {

	/** Request attribute that carries the tenant to {@link CurrentTenantArgumentResolver}. */
	static final String TENANT = "tenantId";

	private final ApiKeyTenantResolver tenants;
	private final AuthProperties properties;
	@Qualifier("handlerExceptionResolver")
	private final HandlerExceptionResolver errors;

	// Exact match on the raw path. Anything unusual, such as "/admin/../v1", needs a key.
	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return properties.publicPaths().contains(request.getRequestURI());
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Optional<String> tenant = findTenant(request);
		if (tenant.isEmpty()) {
			// Controller advice does not see filter exceptions, so hand it over to keep one error format.
			errors.resolveException(request, response, null, new UnauthorizedException());
			return;
		}
		request.setAttribute(TENANT, tenant.get());
		chain.doFilter(request, response);
	}

	private Optional<String> findTenant(HttpServletRequest request) {
		return Optional.ofNullable(request.getHeader(properties.header())).flatMap(tenants::resolve);
	}
}
