package com.rohit.assignment.controller;

import java.net.URI;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The page itself is public and empty. It asks for the API key and then reads /v1/status. */
@RestController
public class AdminController {

	@GetMapping("/")
	public ResponseEntity<Void> home() {
		return ResponseEntity.status(HttpStatus.FOUND).location(URI.create("/admin")).build();
	}

	@GetMapping(path = "/admin", produces = MediaType.TEXT_HTML_VALUE)
	public Resource admin() {
		return new ClassPathResource("pages/admin.html");
	}
}
