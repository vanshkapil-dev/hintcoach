package dev.hintcoach.integration;

import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import dev.hintcoach.config.GeminiProperties;
import dev.hintcoach.dto.ProblemRequest;
import dev.hintcoach.entity.DsaPattern;
import dev.hintcoach.entity.ProgrammingLanguage;
import dev.hintcoach.exception.ApiException;
import dev.hintcoach.exception.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The only class that talks to Google Gemini. It never logs prompts or answers, because they can
 * contain the user's code.
 */
@Component
public class GeminiClient {

	private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

	private static final int MAX_ATTEMPTS = 2;

	private final GeminiProperties properties;
	private final JsonMapper jsonMapper;
	private final RestClient restClient;
	private final JsonNode hintsSchema;
	private final JsonNode codeCheckSchema;

	public GeminiClient(GeminiProperties properties, JsonMapper jsonMapper) {
		this.properties = properties;
		this.jsonMapper = jsonMapper;

		HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(properties.timeout());
		this.restClient = RestClient.builder().baseUrl(properties.baseUrl()).requestFactory(requestFactory).build();

		String patterns = Arrays.stream(DsaPattern.values())
				.map(pattern -> "\"" + pattern.name() + "\"")
				.collect(Collectors.joining(", "));
		this.hintsSchema = jsonMapper.readTree(Prompts.HINTS_SCHEMA.formatted(patterns));
		this.codeCheckSchema = jsonMapper.readTree(Prompts.CODE_CHECK_SCHEMA);
	}

	public AiAnswer<GeneratedHints> generateHints(ProblemRequest problem) {
		return generate("hints", Prompts.HINTS, problem, hintsSchema, GeneratedHints.class,
				AiResponseValidator::validate);
	}

	public CodeAnalysis analyzeCode(ProblemRequest problem, ProgrammingLanguage language, String code) {
		Map<String, Object> input = Map.of("problem", problem, "language", language.getLabel(), "code", code);
		return generate("code-check", Prompts.CODE_CHECK, input, codeCheckSchema, CodeAnalysis.class,
				AiResponseValidator::validate).value();
	}

	/**
	 * Calls Gemini and tries once more if the problem looks temporary: a 429, a 5xx, a timeout, or an answer
	 * that breaks our rules. The second try uses the fallback model, because usually only one model is busy.
	 */
	private <T> AiAnswer<T> generate(String operation, String prompt, Object input, JsonNode schema, Class<T> type,
			Consumer<T> validator) {
		if (properties.apiKey() == null || properties.apiKey().isBlank()) {
			log.error("GEMINI_API_KEY is not set, so new AI answers are not possible");
			throw new ApiException(ErrorCode.AI_NOT_CONFIGURED, "The AI service is not set up on the server yet.");
		}
		for (int attempt = 1;; attempt++) {
			String model = attempt == 1 ? properties.model() : properties.fallbackModel();
			long start = System.nanoTime();
			try {
				T result = callOnce(model, prompt, input, schema, type);
				validator.accept(result);
				log.info("AI call ok: operation={} model={} attempt={} ms={}", operation, model, attempt,
						millisSince(start));
				return new AiAnswer<>(result, model);
			}
			catch (InvalidAiResponseException ex) {
				log.warn("AI answer rejected: operation={} model={} attempt={} ms={} reason={}", operation, model,
						attempt, millisSince(start), ex.getMessage());
				if (attempt == MAX_ATTEMPTS) {
					throw new ApiException(ErrorCode.AI_INVALID_RESPONSE,
							"The AI gave an answer we could not use. Please try again.", ex);
				}
			}
			catch (HttpServerErrorException | HttpClientErrorException.TooManyRequests ex) {
				log.warn("AI call failed: operation={} model={} attempt={} ms={} status={}", operation, model, attempt,
						millisSince(start), ex.getStatusCode().value());
				if (attempt == MAX_ATTEMPTS) {
					throw unavailable(ex);
				}
			}
			catch (HttpClientErrorException ex) {
				log.error("AI request refused: model={} status={}. Check GEMINI_API_KEY and the model name.", model,
						ex.getStatusCode().value());
				throw unavailable(ex);
			}
			catch (RestClientException ex) {
				Throwable cause = ex.getMostSpecificCause();
				log.warn("AI not reachable: operation={} model={} attempt={} ms={} cause={}", operation, model, attempt,
						millisSince(start), cause.getClass().getSimpleName());
				// Without a network, another model does not help. After a timeout, it often does.
				if (attempt == MAX_ATTEMPTS || !(cause instanceof HttpTimeoutException)) {
					throw unavailable(ex);
				}
			}
			waitBeforeRetry();
		}
	}

	private <T> T callOnce(String model, String prompt, Object input, JsonNode schema, Class<T> type) {
		Map<String, Object> body = Map.of(
				"systemInstruction", Map.of("parts", List.of(Map.of("text", prompt))),
				"contents", List.of(Map.of(
						"role", "user",
						"parts", List.of(Map.of("text", jsonMapper.writeValueAsString(input))))),
				"generationConfig", Map.of(
						"responseMimeType", "application/json",
						"responseJsonSchema", schema));

		JsonNode response = restClient.post()
				.uri("/v1beta/models/{model}:generateContent", model)
				// In a header, not in the URL: URLs often end up in logs.
				.header("x-goog-api-key", properties.apiKey())
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.retrieve()
				.body(JsonNode.class);

		String answer = extractText(response);
		try {
			return jsonMapper.readValue(answer, type);
		}
		catch (JacksonException ex) {
			throw new InvalidAiResponseException("answer is not the JSON we asked for");
		}
	}

	private static String extractText(JsonNode response) {
		if (response == null) {
			throw new InvalidAiResponseException("empty response");
		}
		JsonNode candidate = response.path("candidates").path(0);
		String finishReason = candidate.path("finishReason").asString("NONE");
		if (!finishReason.equals("STOP")) {
			// For example MAX_TOKENS (cut off) or SAFETY (blocked): the text is not complete.
			throw new InvalidAiResponseException("finishReason is " + finishReason);
		}
		StringBuilder text = new StringBuilder();
		for (JsonNode part : candidate.path("content").path("parts")) {
			if (!part.path("thought").asBoolean(false)) {
				text.append(part.path("text").asString(""));
			}
		}
		return text.toString();
	}

	private static ApiException unavailable(Exception cause) {
		return new ApiException(ErrorCode.AI_UNAVAILABLE,
				"The AI service is not available right now. Please try again in a moment.", cause);
	}

	private void waitBeforeRetry() {
		try {
			Thread.sleep(properties.retryDelay());
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw unavailable(ex);
		}
	}

	private static long millisSince(long startNanos) {
		return (System.nanoTime() - startNanos) / 1_000_000;
	}
}
