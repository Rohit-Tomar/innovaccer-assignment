package com.rohit.assignment.filter;

import java.io.IOException;

import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

/** A request whose body can only be read up to a limit. */
class SizeLimitedRequest extends HttpServletRequestWrapper {

	private final long maxBytes;
	private ServletInputStream limited;

	SizeLimitedRequest(HttpServletRequest request, long maxBytes) {
		super(request);
		this.maxBytes = maxBytes;
	}

	// Always the same stream, so the count does not start again.
	@Override
	public ServletInputStream getInputStream() throws IOException {
		if (limited == null) {
			limited = new LimitedStream(super.getInputStream(), maxBytes);
		}
		return limited;
	}
}
