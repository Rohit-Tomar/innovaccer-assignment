package com.rohit.assignment.model;

/** A null filter means "any". */
public record WorklistFilter(String careManager, String measure, String language, int page, int size) {
}
