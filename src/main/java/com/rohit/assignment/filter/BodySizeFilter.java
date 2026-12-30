package com.rohit.assignment.filter;

import java.io.IOException;

import com.rohit.assignment.config.AppProperties;
import com.rohit.assignment.exception.errors.PageTooLargeException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** Stops huge bodies early. The row limit alone is too late: it runs after the whole JSON is in memory. */
@Component
@Order(30)
public class BodySizeFilter extends OncePerRequestFilter {

	private final long maxBytes;
	private final HandlerExceptionResolver errors;

	public BodySizeFilter(AppProperties properties, @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) {
		this.maxBytes = properties.ingest().maxBody().toBytes();
		this.errors = errors;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (request.getContentLengthLong() > maxBytes) {
			errors.resolveException(request, response, null, new PageTooLargeException());
			return;
		}
		// A chunked request has no Content-Length, so its bytes are also counted while they are read.
		chain.doFilter(new HttpServletRequestWrapper(request) {
			private ServletInputStream limited;

			@Override
			public ServletInputStream getInputStream() throws IOException {
				if (limited == null) {
					limited = new LimitedStream(super.getInputStream(), maxBytes);
				}
				return limited;
			}
		}, response);
	}

	private static final class LimitedStream extends ServletInputStream {

		private final ServletInputStream source;
		private long left;

		private LimitedStream(ServletInputStream source, long maxBytes) {
			this.source = source;
			this.left = maxBytes;
		}

		@Override
		public int read() throws IOException {
			int value = source.read();
			count(value == -1 ? 0 : 1);
			return value;
		}

		@Override
		public int read(byte[] buffer, int offset, int length) throws IOException {
			int read = source.read(buffer, offset, length);
			count(Math.max(read, 0));
			return read;
		}

		private void count(int bytes) {
			left -= bytes;
			if (left < 0) {
				throw new PageTooLargeException();
			}
		}

		@Override
		public boolean isFinished() {
			return source.isFinished();
		}

		@Override
		public boolean isReady() {
			return source.isReady();
		}

		@Override
		public void setReadListener(ReadListener listener) {
			source.setReadListener(listener);
		}
	}
}
