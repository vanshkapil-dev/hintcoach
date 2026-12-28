package dev.hintcoach.api;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import dev.hintcoach.ApiTest;
import dev.hintcoach.config.JwtProperties;
import dev.hintcoach.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthApiTest extends ApiTest {

	private static final String PASSWORD = "correct-horse";

	@Autowired
	JwtEncoder jwtEncoder;
	@Autowired
	JwtProperties jwtProperties;

	@Test
	void registerLoginAndUseTheToken() throws Exception {
		String email = newEmail();
		postJson("/api/auth/register", null, credentials(email.toUpperCase(), PASSWORD))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.token").isNotEmpty());

		String body = postJson("/api/auth/login", null, credentials(email, PASSWORD))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String token = json.readTree(body).path("token").asString();

		getJson("/api/auth/me", token).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
	}

	@Test
	void passwordIsStoredAsABcryptHash() throws Exception {
		String email = newEmail();
		postJson("/api/auth/register", null, credentials(email, PASSWORD)).andExpect(status().isCreated());

		assertThat(userRepository.findByEmail(email).orElseThrow().getPasswordHash())
				.startsWith("$2").doesNotContain(PASSWORD);
	}

	@Test
	void sameEmailCannotRegisterTwice() throws Exception {
		String email = newEmail();
		postJson("/api/auth/register", null, credentials(email, PASSWORD)).andExpect(status().isCreated());
		postJson("/api/auth/register", null, credentials(email, "another-password"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("EMAIL_TAKEN"));
	}

	@Test
	void wrongPasswordAndUnknownEmailLookTheSame() throws Exception {
		String email = newEmail();
		postJson("/api/auth/register", null, credentials(email, PASSWORD));

		String wrongPassword = postJson("/api/auth/login", null, credentials(email, "wrong-password"))
				.andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
		String unknownEmail = postJson("/api/auth/login", null, credentials(newEmail(), PASSWORD))
				.andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();

		assertThat(wrongPassword).isEqualTo(unknownEmail).contains("INVALID_CREDENTIALS");
	}

	@Test
	void invalidInputListsTheFieldsButNotTheValues() throws Exception {
		postJson("/api/auth/register", null, credentials("not-an-email", "short"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.fields.email").exists())
				.andExpect(jsonPath("$.fields.password").value("must be 8 to 72 characters"))
				.andExpect(content().string(org.hamcrest.Matchers.not(containsString("short"))));
	}

	@Test
	void passwordOver72BytesIsRefusedInsteadOfCrashing() throws Exception {
		postJson("/api/auth/register", null, credentials(newEmail(), "é".repeat(40)))
				.andExpect(status().isBadRequest());
	}

	@Test
	void loginAttemptsPerEmailAreLimited() throws Exception {
		String email = newEmail();
		int last = 0;
		for (int i = 0; i < 25 && last != 429; i++) {
			last = postJson("/api/auth/login", null, credentials(email, "wrong-password"))
					.andReturn().getResponse().getStatus();
		}
		assertThat(last).isEqualTo(429);
	}

	@Test
	void missingBrokenAndExpiredTokensAreRefused() throws Exception {
		Long userId = newUser();
		String valid = tokenFor(userId);
		Clock tenDaysAgo = Clock.fixed(Instant.now().minus(Duration.ofDays(10)), ZoneOffset.UTC);
		String expired = new JwtService(jwtEncoder, jwtProperties, tenDaysAgo).createToken(userId).getTokenValue();
		int signatureStart = valid.lastIndexOf('.') + 1;
		String tampered = valid.substring(0, signatureStart) + "AAAA" + valid.substring(signatureStart + 4);

		getJson("/api/usage", valid).andExpect(status().isOk());
		for (String token : new String[] { null, "nonsense", tampered, expired }) {
			getJson("/api/usage", token)
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
		}
	}

	@Test
	void weakJwtSecretStopsTheApp() {
		assertThatThrownBy(() -> new JwtProperties("too-short", Duration.ofDays(1)))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("JWT_SECRET");
	}

	private static String newEmail() {
		return UUID.randomUUID() + "@example.com";
	}

	private static Map<String, String> credentials(String email, String password) {
		return Map.of("email", email, "password", password);
	}
}
