package com.rohit.assignment.security;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.exception.UnauthorizedException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** Only authenticates. The tenant always comes from the key; a caller can never choose it. */
@Component
@Order(20)
public class ApiKeyFilter extends OncePerRequestFilter {

	public static final String TENANT = "tenantId";
	static final String HEADER = "X-API-Key";

	private final ApiKeyTenantResolver tenants;
	private final HandlerExceptionResolver errors;
	private final Set<String> publicPaths;

	public ApiKeyFilter(ApiKeyTenantResolver tenants, AppProperties properties,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) {
		this.tenants = tenants;
		this.errors = errors;
		this.publicPaths = properties.security().publicPaths();
	}

	// Exact match on the raw path. Anything unusual, such as "/admin/../v1", needs a key.
	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return publicPaths.contains(request.getRequestURI());
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Optional<String> tenant = Optional.ofNullable(request.getHeader(HEADER)).flatMap(tenants::resolve);
		if (tenant.isEmpty()) {
			// Controller advice does not see filter exceptions, so hand it over to keep one error format.
			errors.resolveException(request, response, null, new UnauthorizedException());
			return;
		}
		request.setAttribute(TENANT, tenant.get());
		chain.doFilter(request, response);
	}
}
