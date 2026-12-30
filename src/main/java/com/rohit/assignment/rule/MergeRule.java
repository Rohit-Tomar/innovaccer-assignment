package com.rohit.assignment.rule;

import com.rohit.assignment.model.GoldenRecord;
import com.rohit.assignment.model.MergeContext;

/** Fills its own part of the golden record. Rules never read each other's output, so their order does not matter. */
public interface MergeRule {

	void apply(MergeContext context, GoldenRecord.Builder golden);
}
