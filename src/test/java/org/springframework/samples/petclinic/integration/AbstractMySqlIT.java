package org.springframework.samples.petclinic.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.samples.petclinic.MysqlTestApplication;
import org.springframework.samples.petclinic.owner.OwnerRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * Base class for the end-to-end integration tests (E05), run by Failsafe.
 * <p>
 * The whole application starts on a random port with the {@code mysql} profile. The
 * database is a disposable MySQL container started by Testcontainers (see
 * {@link MysqlTestApplication}), initialised with the project's own
 * {@code db/mysql/schema.sql} and {@code data.sql}: every run starts from the same seeded
 * dataset. The container is shared by all {@code *IT} classes through Spring's test
 * context cache.
 * <p>
 * Requests go through real HTTP, so each test covers controller, validation, JPA
 * repository and MySQL together. Redirects are not followed automatically so that the
 * tests can check where the application sends the user.
 * <p>
 * Docker is required. These tests are deliberately not marked
 * {@code disabledWithoutDocker}: without Docker they fail instead of being silently
 * skipped, so the pipeline cannot pass without running them.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("mysql")
@Import(MysqlTestApplication.class)
abstract class AbstractMySqlIT {

	// Tomcat may append ";jsessionid=..." to the redirect URL on the first request
	private static final Pattern OWNER_URL = Pattern.compile("/owners/(\\d+)(;.*)?$");

	@LocalServerPort
	private int port;

	@Autowired
	protected OwnerRepository owners;

	protected RestClient http;

	@BeforeEach
	void createHttpClient() {
		HttpClient noRedirects = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
		this.http = RestClient.builder()
			.baseUrl("http://localhost:" + this.port)
			.requestFactory(new JdkClientHttpRequestFactory(noRedirects))
			// fixed language: assertions on UI messages must not depend on the machine
			.defaultHeader(HttpHeaders.ACCEPT_LANGUAGE, "en")
			.build();
	}

	protected ResponseEntity<String> get(String uri) {
		return this.http.get().uri(uri).retrieve().toEntity(String.class);
	}

	protected ResponseEntity<String> postForm(String uri, MultiValueMap<String, String> form) {
		return this.http.post()
			.uri(uri)
			.contentType(MediaType.APPLICATION_FORM_URLENCODED)
			.body(form)
			.retrieve()
			.toEntity(String.class);
	}

	/**
	 * Unique last name for each test, so tests do not depend on each other or on their
	 * execution order even though they share one database.
	 */
	protected static String uniqueLastName() {
		return "It" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
	}

	protected static MultiValueMap<String, String> ownerForm(String lastName, String telephone) {
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("firstName", "Sami");
		form.add("lastName", lastName);
		form.add("address", "15 Avenue Habib Bourguiba");
		form.add("city", "Ariana");
		form.add("telephone", telephone);
		return form;
	}

	/**
	 * Creates an owner through the web form and returns the id the application assigned.
	 */
	protected int createOwner(String lastName) {
		ResponseEntity<String> response = postForm("/owners/new", ownerForm(lastName, "0612345678"));
		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
		return ownerIdFrom(response.getHeaders().getLocation());
	}

	protected static int ownerIdFrom(URI location) {
		assertThat(location).as("redirect location").isNotNull();
		Matcher matcher = OWNER_URL.matcher(location.getPath());
		assertThat(matcher.find()).as("redirect to an owner page: " + location).isTrue();
		return Integer.parseInt(matcher.group(1));
	}

}
