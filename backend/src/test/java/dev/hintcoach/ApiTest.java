package dev.hintcoach;

import java.time.Instant;
import java.util.UUID;

import dev.hintcoach.entity.User;
import dev.hintcoach.integration.GeminiClient;
import dev.hintcoach.repository.UserRepository;
import dev.hintcoach.security.JwtService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Base for tests that send HTTP requests through the whole app. Only the Gemini call is mocked. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class ApiTest implements EmbeddedDatabase {

	@Autowired
	protected MockMvc mvc;

	@Autowired
	protected JsonMapper json;

	@Autowired
	protected UserRepository userRepository;

	@Autowired
	protected JwtService jwtService;

	@MockitoBean
	protected GeminiClient geminiClient;

	protected Long newUser() {
		User user = new User(UUID.randomUUID() + "@example.com", "unused-hash", Instant.now());
		return userRepository.save(user).getId();
	}

	protected String tokenFor(Long userId) {
		return jwtService.createToken(userId).getTokenValue();
	}

	protected ResultActions postJson(String url, String token, Object body) throws Exception {
		String content = body instanceof String text ? text : json.writeValueAsString(body);
		var request = post(url).contentType(MediaType.APPLICATION_JSON).content(content);
		if (token != null) {
			request.header("Authorization", "Bearer " + token);
		}
		return mvc.perform(request);
	}

	protected ResultActions deleteJson(String url, String token) throws Exception {
		return mvc.perform(delete(url).header("Authorization", "Bearer " + token));
	}

	protected ResultActions getJson(String url, String token) throws Exception {
		var request = get(url);
		if (token != null) {
			request.header("Authorization", "Bearer " + token);
		}
		return mvc.perform(request);
	}
}
