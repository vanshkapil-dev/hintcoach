package dev.hintcoach.api;

import dev.hintcoach.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.hamcrest.Matchers.hasKey;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rules that apply to every endpoint: CORS, rate limits, error format, docs and health. */
@TestPropertySource(properties = {
		"hintcoach.limits.requests-per-minute=5",
		"hintcoach.limits.auth-requests-per-minute=3",
		"hintcoach.cors.allowed-origins=chrome-extension://goodextension"
})
class HttpRulesTest extends ApiTest {

	@Test
	void healthAndDocsArePublic() throws Exception {
		mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
		mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
		mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
				.andExpect(jsonPath("$.paths", hasKey("/api/auth/register")))
				.andExpect(jsonPath("$.paths", hasKey("/api/auth/login")))
				.andExpect(jsonPath("$.paths", hasKey("/api/auth/me")))
				.andExpect(jsonPath("$.paths", hasKey("/api/problems")))
				.andExpect(jsonPath("$.paths", hasKey("/api/hints")))
				.andExpect(jsonPath("$.paths", hasKey("/api/code-checks")))
				.andExpect(jsonPath("$.paths", hasKey("/api/progress")))
				.andExpect(jsonPath("$.paths", hasKey("/api/usage")));
	}

	@Test
	void onlyOurExtensionPassesCors() throws Exception {
		mvc.perform(options("/api/hints").header("Origin", "chrome-extension://goodextension")
						.header("Access-Control-Request-Method", "POST"))
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", "chrome-extension://goodextension"));
		mvc.perform(options("/api/auth/me").header("Origin", "chrome-extension://goodextension")
						.header("Access-Control-Request-Method", "DELETE"))
				.andExpect(status().isOk());
		mvc.perform(options("/api/hints").header("Origin", "https://evil.example")
						.header("Access-Control-Request-Method", "POST"))
				.andExpect(status().isForbidden());
	}

	@Test
	void errorsHaveOneFormatAndHideDetails() throws Exception {
		String token = tokenFor(newUser());
		getJson("/api/does-not-exist", token).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error").value("NOT_FOUND"));
		getJson("/api/hints", token).andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"));
		postJson("/api/hints", token, "{ not json").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"))
				.andExpect(jsonPath("$.trace").doesNotExist());
	}

	@Test
	void tooManyRequestsPerUserAreRefused() throws Exception {
		String busy = tokenFor(newUser());
		int last = 0;
		for (int i = 0; i < 15 && last != 429; i++) {
			last = getJson("/api/usage", busy).andReturn().getResponse().getStatus();
		}
		org.assertj.core.api.Assertions.assertThat(last).isEqualTo(429);
		getJson("/api/usage", tokenFor(newUser())).andExpect(status().isOk());
	}

	@Test
	void tooManyAnonymousRequestsPerAddressAreRefused() throws Exception {
		int last = 0;
		for (int i = 0; i < 10 && last != 429; i++) {
			last = postJson("/api/auth/login", null, "{}").andReturn().getResponse().getStatus();
		}
		org.assertj.core.api.Assertions.assertThat(last).isEqualTo(429);
	}
}
