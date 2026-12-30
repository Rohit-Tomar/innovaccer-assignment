package com.rohit.assignment.model;

import java.time.Instant;
import java.util.List;

public record WorklistPage(Instant calculatedAt, long total, int page, int size, List<WorklistEntry> entries) {
}
