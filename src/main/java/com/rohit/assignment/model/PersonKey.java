package com.rohit.assignment.model;

/** SHA-256 of last name, birth year and phone, so the plain values never leave the factory. */
public record PersonKey(String digest) {
}
