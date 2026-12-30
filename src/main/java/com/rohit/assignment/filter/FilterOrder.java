package com.rohit.assignment.filter;

import lombok.experimental.UtilityClass;

/** Lower runs first: every log line needs a request ID, and only known callers may send a body. */
@UtilityClass
public class FilterOrder {

	public static final int REQUEST_ID = 10;
	public static final int API_KEY = 20;
	public static final int BODY_SIZE = 30;
}
