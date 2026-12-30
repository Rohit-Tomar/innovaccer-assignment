package com.rohit.assignment.model;

import java.math.BigDecimal;

/** One callable member with the parts of the score, so a care manager can see why the member is ranked here. */
public record WorklistEntry(GoldenRecord member, BigDecimal priority, int weeksSinceContact) {
}
