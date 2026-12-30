package com.rohit.assignment;

import static com.rohit.assignment.support.Members.JSON;
import static com.rohit.assignment.support.Members.member;
import static com.rohit.assignment.support.Members.memberV2;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.rohit.assignment.support.IntegrationTest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Value;

import tools.jackson.databind.JsonNode;

/** Uses real HTTP, so the filters, limits and error format are tested as a caller sees them. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ExtendWith(OutputCaptureExtension.class)
class HttpApiTest extends IntegrationTest {

	private static final String SECRET_ID = "SECRET-ID-77";
	private static final String SECRET_NAME = "Secretname";

	private final HttpClient http = HttpClient.newHttpClient();

	@Value("${local.server.port}")
	private int port;

	private HttpResponse<String> send(String method, String path, String key, BodyPublisher body) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.header("Content-Type", "application/json").method(method, body);
		if (key != null) {
			request.header("X-API-Key", key);
		}
		return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> post(String path, Object body) throws Exception {
		return send("POST", path, KEY, BodyPublishers.ofString(JSON.writeValueAsString(body)));
	}

	private HttpResponse<String> postText(String path, String body) throws Exception {
		return send("POST", path, KEY, BodyPublishers.ofString(body));
	}

	private static void assertError(HttpResponse<String> response, int status, String code) {
		assertThat(response.statusCode()).isEqualTo(status);
		JsonNode body = JSON.readTree(response.body());
		assertThat(body.get("status").asString()).isEqualTo("ERROR");
		assertThat(body.get("message").asString()).isNotBlank();
		assertThat(body.get("detail").get("code").asString()).isEqualTo(code);
	}

	private static Map<String, Object> page(Object... rows) {
		return Map.of("snapshot_date", "2026-12-21", "page", 1, "data", List.of(rows));
	}

	@Test
	void ingestThenLookupThenSearch() throws Exception {
		HttpResponse<String> ingested = post("/v1/ingestions/members", page(member("A"), member("B", "open_gaps", 5)));
		assertThat(ingested.statusCode()).isEqualTo(200);
		JsonNode detail = JSON.readTree(ingested.body()).get("detail");
		assertThat(detail.get("inserted").asInt()).isEqualTo(1);
		assertThat(detail.get("rejected").asInt()).as("one bad row does not reject the page").isEqualTo(1);

		assertThat(post("/v1/members/lookup", Map.of("memberId", "A")).body()).contains("\"SUCCESS\"", "\"careManager\":\"Manager A.\"");
		JsonNode worklist = JSON.readTree(post("/v1/worklist/search", Map.of("careManager", "Manager A.")).body()).get("detail");
		assertThat(worklist.get("total").asInt()).isEqualTo(1);
		assertThat(worklist.get("calculatedAt").asString()).isNotBlank();
	}

	@ParameterizedTest
	@ValueSource(strings = { "/v1/status", "/v1/members/lookup", "/admin/", "/admin/../v1/status", "/metrics/x", "/unknown" })
	void everythingElseNeedsAKey(String path) throws Exception {
		assertError(send("GET", path, null, BodyPublishers.noBody()), 401, "UNAUTHORIZED");
		assertError(send("GET", path, "wrong-key-wrong-key", BodyPublishers.noBody()), 401, "UNAUTHORIZED");
	}

	@ParameterizedTest
	@ValueSource(strings = { "/health/liveness", "/health/readiness", "/admin", "/metrics" })
	void publicPagesNeedNoKey(String path) throws Exception {
		assertThat(send("GET", path, null, BodyPublishers.noBody()).statusCode()).isEqualTo(200);
	}

	/** The call that tells an operator whether the app is running and connected to its database. */
	@Test
	void readinessShowsThatTheDatabaseIsUpWithoutDetails() throws Exception {
		HttpResponse<String> response = send("GET", "/health/readiness", null, BodyPublishers.noBody());
		assertThat(response.statusCode()).isEqualTo(200);
		JsonNode health = JSON.readTree(response.body());
		assertThat(health.get("status").asString()).isEqualTo("UP");
		assertThat(health.get("components").get("db").get("status").asString()).isEqualTo("UP");
		assertThat(response.body()).doesNotContain("details", "jdbc:", "PostgreSQL");
	}

	@Test
	void aKeyOpensOnlyItsOwnPlan() throws Exception {
		ingest("2026-12-21", member("A"));
		String body = "{\"memberId\":\"A\"}";
		assertThat(send("POST", "/v1/members/lookup", KEY, BodyPublishers.ofString(body)).statusCode()).isEqualTo(200);
		assertError(send("POST", "/v1/members/lookup", OTHER_KEY, BodyPublishers.ofString(body)), 404, "MEMBER_NOT_FOUND");
	}

	@Test
	void explainsWhatIsWrongWithTheRequest() throws Exception {
		assertError(postText("/v1/ingestions/members", "{\"data\":[]}"), 400, "INVALID_FIELD");
		assertError(postText("/v1/ingestions/members", "{oops"), 400, "UNREADABLE_BODY");
		assertError(post("/v1/ingestions/members?schemaVersion=v9", page()), 400, "UNKNOWN_SCHEMA_VERSION");
		assertError(post("/v1/members/lookup", Map.of("memberId", " ")), 400, "INVALID_FIELD");
		assertError(post("/v1/worklist/search", Map.of("measure", "XYZ")), 400, "UNKNOWN_MEASURE");
		assertError(post("/v1/worklist/search", Map.of("size", 101)), 400, "PAGE_SIZE_TOO_LARGE");
		assertError(send("GET", "/v1/members/lookup", KEY, BodyPublishers.noBody()), 405, "INVALID_REQUEST");
		assertError(send("GET", "/v1/nothing", KEY, BodyPublishers.noBody()), 404, "INVALID_REQUEST");
		assertThat(count("ingest_run")).as("nothing was processed").isZero();
	}

	@Test
	void v2PageIsRecognisedByItsOwnVersionNumber() throws Exception {
		Map<String, Object> page = Map.of("version", 2, "page", 1, "total_pages", 1, "data",
				List.of(memberV2("A", "2026-12-26T09:00:00Z"), memberV2(SECRET_ID, "2026-12-26T09:00:00Z", "gaps", SECRET_NAME)));

		JsonNode detail = JSON.readTree(post("/v1/ingestions/members", page).body()).get("detail");

		assertThat(detail.get("inserted").asInt()).isEqualTo(1);
		assertThat(detail.get("rejected").asInt()).isEqualTo(1);
		assertThat(post("/v1/members/lookup", Map.of("memberId", "A")).body()).contains("\"lastContactOutcome\":\"voicemail\"");
		assertThat(post("/v1/ingestions/members?schemaVersion=v2", page).statusCode()).isEqualTo(200);
		assertError(post("/v1/ingestions/members?schemaVersion=v1", page), 400, "INVALID_FIELD");

		JsonNode setAside = JSON.readTree(send("GET", "/v1/dead-letters", KEY, BodyPublishers.noBody()).body()).get("detail");
		assertThat(setAside.size()).isEqualTo(1);
		assertThat(setAside.get(0).get("field").asString()).isEqualTo("gaps");
		assertThat(setAside.get(0).get("memberId").asString()).isEqualTo(SECRET_ID);
		assertThat(setAside.toString()).doesNotContain(SECRET_NAME, "Testa", "5550100");
		assertThat(send("GET", "/v1/dead-letters", OTHER_KEY, BodyPublishers.noBody()).body()).contains("\"detail\":[]");
		assertError(send("GET", "/v1/dead-letters", null, BodyPublishers.noBody()), 401, "UNAUTHORIZED");
	}

	@Test
	void tooManyRowsOrBytesAreRefused() throws Exception {
		assertError(post("/v1/ingestions/members", page(Collections.nCopies(251, Map.of()).toArray())), 413, "PAGE_TOO_LARGE");

		byte[] huge = ("{\"snapshot_date\":\"2026-12-21\",\"data\":[\"" + "x".repeat(1_100_000) + "\"]}").getBytes(StandardCharsets.UTF_8);
		assertError(send("POST", "/v1/ingestions/members", KEY, BodyPublishers.ofByteArray(huge)), 413, "PAGE_TOO_LARGE");
		// A stream is sent in chunks without a Content-Length.
		assertError(send("POST", "/v1/ingestions/members", KEY,
				BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(huge))), 413, "PAGE_TOO_LARGE");
	}

	@Test
	void memberValuesNeverReachLogsOrErrors(CapturedOutput output) throws Exception {
		Map<String, Object> secret = member(SECRET_ID, "last_name", SECRET_NAME, "phone", "(555) 777-0177");
		StringBuilder errors = new StringBuilder();

		post("/v1/ingestions/members", page(secret, member(SECRET_ID, "open_gaps", SECRET_NAME)));
		post("/v1/members/lookup", Map.of("memberId", SECRET_ID));
		post("/v1/worklist/search", Map.of("careManager", SECRET_NAME));
		errors.append(postText("/v1/ingestions/members", "{\"snapshot_date\":\"" + SECRET_NAME + "\",\"data\":[]}").body());
		errors.append(postText("/v1/ingestions/members", "{\"" + SECRET_ID + "\": oops").body());
		errors.append(post("/v1/members/lookup", Map.of("memberId", SECRET_ID + SECRET_NAME)).body());

		// Force a unique-key error, whose Postgres detail normally shows the stored values.
		jdbc.execute("CREATE UNIQUE INDEX break_it ON golden_record (last_name)");
		try {
			errors.append(post("/v1/ingestions/members", page(member("Z", "last_name", SECRET_NAME, "phone", "(555) 777-0178"))).body());
		}
		finally {
			jdbc.execute("DROP INDEX break_it");
		}

		assertThat(errors.toString()).contains("INTERNAL_ERROR").doesNotContain(SECRET_ID, SECRET_NAME, "777-01");
		assertThat(output.getAll()).contains("Page ingested", "SQL_23505").doesNotContain(SECRET_ID, SECRET_NAME, "777-01");
	}
}
