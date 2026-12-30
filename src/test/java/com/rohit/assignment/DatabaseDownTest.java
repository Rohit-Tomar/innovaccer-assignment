package com.rohit.assignment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** Has its own settings with a port where nothing listens, so the Postgres of the other tests is not touched. */
@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:postgresql://localhost:1/none",
		"spring.datasource.hikari.connection-timeout=250",
		"spring.flyway.enabled=false",
		"app.auth.api-keys[0].tenant=plan-a",
		"app.auth.api-keys[0].key=test-key-for-plan-a" })
@AutoConfigureMockMvc
class DatabaseDownTest {

	@Autowired
	private MockMvc http;

	@Test
	void readinessIsDownButTheAppIsStillAlive() throws Exception {
		http.perform(get("/health/readiness"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.status").value("DOWN"))
				.andExpect(jsonPath("$.components.db.status").value("DOWN"))
				.andExpect(jsonPath("$.components.db.details").doesNotExist());
		http.perform(get("/health/liveness")).andExpect(status().isOk());
	}
}
