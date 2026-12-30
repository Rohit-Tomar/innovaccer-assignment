package com.rohit.assignment.filter;

import java.io.IOException;

import com.rohit.assignment.exception.errors.PageTooLargeException;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;

import lombok.AllArgsConstructor;

/** Counts the bytes while they are read and stops as soon as there are too many. */
@AllArgsConstructor
class LimitedStream extends ServletInputStream {

	private static final int END_OF_STREAM = -1;

	private final ServletInputStream source;
	private long bytesLeft;

	@Override
	public int read() throws IOException {
		int value = source.read();
		if (value != END_OF_STREAM) {
			count(1);
		}
		return value;
	}

	@Override
	public int read(byte[] buffer, int offset, int length) throws IOException {
		int bytesRead = source.read(buffer, offset, length);
		if (bytesRead != END_OF_STREAM) {
			count(bytesRead);
		}
		return bytesRead;
	}

	private void count(int bytes) {
		bytesLeft -= bytes;
		if (bytesLeft < 0) {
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
