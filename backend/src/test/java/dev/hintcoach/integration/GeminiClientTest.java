package dev.hintcoach.integration;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.hintcoach.TestData;
import dev.hintcoach.config.GeminiProperties;
import dev.hintcoach.entity.DsaPattern;
import dev.hintcoach.entity.ProgrammingLanguage;
import dev.hintcoach.exception.ApiException;
import dev.hintcoach.exception.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Sends real HTTP requests to a small local server that plays the role of Gemini. */
@ExtendWith(OutputCaptureExtension.class)
class GeminiClientTest {

	private record Reply(int status, String body, long delayMillis) {
	}

	private final JsonMapper json = JsonMapper.builder().build();
	private final Queue<Reply> replies = new ArrayDeque<>();
	private final List<JsonNode> requests = new CopyOnWriteArrayList<>();
	private final List<String> apiKeys = new CopyOnWriteArrayList<>();
	private final List<String> urls = new CopyOnWriteArrayList<>();
	private HttpServer server;

	@BeforeEach
	void startServer() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.setExecutor(Executors.newCachedThreadPool());
		server.createContext("/", this::handle);
		server.start();
	}

	@AfterEach
	void stopServer() {
		server.stop(0);
	}

	@Test
	void returnsParsedHintsAndSendsTheRightRequest() {
		replyWithAnswer(json.writeValueAsString(TestData.HINTS));

		AiAnswer<GeneratedHints> answer = client("secret-key").generateHints(TestData.problem("two-sum"));

		assertThat(answer).isEqualTo(new AiAnswer<>(TestData.HINTS, "test-model"));
		assertThat(urls).containsExactly("/v1beta/models/test-model:generateContent");
		assertThat(apiKeys).containsExactly("secret-key");
		JsonNode request = requests.getFirst();
		assertThat(request.at("/systemInstruction/parts/0/text").asString()).contains("Never write code");
		assertThat(request.at("/contents/0/parts/0/text").asString()).contains("two-sum");
		assertThat(request.at("/generationConfig/responseMimeType").asString()).isEqualTo("application/json");
		assertThat(request.at("/generationConfig/responseJsonSchema/properties/pattern/enum").size())
				.isEqualTo(DsaPattern.values().length);
	}

	@Test
	void returnsParsedAnalysisAndNeverLogsTheCode(CapturedOutput output) {
		replies.add(new Reply(500, "{}", 0));
		replyWithAnswer(json.writeValueAsString(TestData.ANALYSIS));

		CodeAnalysis analysis = client("secret-key").analyzeCode(TestData.problem("two-sum"),
				ProgrammingLanguage.CPP, "int mySecretVariable = 42;");

		assertThat(analysis).isEqualTo(TestData.ANALYSIS);
		assertThat(requests.getLast().at("/contents/0/parts/0/text").asString())
				.contains("mySecretVariable").contains("C++");
		assertThat(output).contains("AI call ok").doesNotContain("mySecretVariable").doesNotContain("secret-key");
	}

	@Test
	void triesTheFallbackModelWhenTheMainModelIsBusy() {
		replies.add(new Reply(503, "{}", 0));
		replyWithAnswer(json.writeValueAsString(TestData.HINTS));

		assertThat(client("key").generateHints(TestData.newProblem()))
				.isEqualTo(new AiAnswer<>(TestData.HINTS, "test-fallback"));
		assertThat(urls).containsExactly("/v1beta/models/test-model:generateContent",
				"/v1beta/models/test-fallback:generateContent");
	}

	@Test
	void triesTheFallbackModelAfter429() {
		replies.add(new Reply(429, "{}", 0));
		replyWithAnswer(json.writeValueAsString(TestData.HINTS));

		assertThat(client("key").generateHints(TestData.newProblem()).model()).isEqualTo("test-fallback");
	}

	@Test
	void givesUpAfterTwoServerErrors() {
		replies.add(new Reply(503, "{}", 0));
		replies.add(new Reply(503, "{}", 0));

		assertFails(client("key"), ErrorCode.AI_UNAVAILABLE);
		assertThat(requests).hasSize(2);
	}

	@Test
	void doesNotRetryWhenTheKeyIsRefused() {
		replies.add(new Reply(400, "{\"error\":{\"message\":\"API key not valid\"}}", 0));

		assertFails(client("wrong"), ErrorCode.AI_UNAVAILABLE);
		assertThat(requests).hasSize(1);
	}

	@Test
	void triesTheFallbackModelAfterATimeout() {
		replies.add(new Reply(200, "{}", 3_000));
		replyWithAnswer(json.writeValueAsString(TestData.HINTS));

		assertThat(client("key").generateHints(TestData.newProblem()).model()).isEqualTo("test-fallback");
	}

	@Test
	void givesUpAfterTwoTimeouts() {
		replies.add(new Reply(200, "{}", 4_000));
		replies.add(new Reply(200, "{}", 4_000));

		long start = System.nanoTime();
		assertFails(client("key"), ErrorCode.AI_UNAVAILABLE);

		assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofMillis(3_500));
		assertThat(requests).hasSize(2);
	}

	@Test
	void doesNotTryAgainWhenGeminiCannotBeReached(CapturedOutput output) {
		server.stop(0);

		assertFails(client("key"), ErrorCode.AI_UNAVAILABLE);

		assertThat(output).contains("attempt=1").doesNotContain("attempt=2");
	}

	@Test
	void rejectsAnswerWithCodeButAcceptsAGoodRetry() {
		replyWithAnswer(json.writeValueAsString(new GeneratedHints(DsaPattern.HASHING, "a", "b", "```java\nx\n```")));
		replyWithAnswer(json.writeValueAsString(TestData.HINTS));

		assertThat(client("key").generateHints(TestData.newProblem()).value()).isEqualTo(TestData.HINTS);
		assertThat(requests).hasSize(2);
	}

	@Test
	void failsWhenTheAnswerStaysInvalid() {
		replyWithAnswer("this is not json");
		replyWithAnswer("{\"pattern\":\"NOT_A_PATTERN\",\"level1\":\"a\",\"level2\":\"b\",\"level3\":\"c\"}");

		assertFails(client("key"), ErrorCode.AI_INVALID_RESPONSE);
	}

	@Test
	void rejectsAnswerThatWasCutOffOrBlocked() {
		replies.add(new Reply(200, "{\"candidates\":[{\"finishReason\":\"MAX_TOKENS\"}]}", 0));
		replies.add(new Reply(200, "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}", 0));

		assertFails(client("key"), ErrorCode.AI_INVALID_RESPONSE);
	}

	@Test
	void missingKeyFailsWithoutCallingGemini() {
		assertFails(client(""), ErrorCode.AI_NOT_CONFIGURED);
		assertThat(requests).isEmpty();
	}

	private static void assertFails(GeminiClient client, ErrorCode expected) {
		assertThatThrownBy(() -> client.generateHints(TestData.newProblem()))
				.isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCode()).isEqualTo(expected));
	}

	private GeminiClient client(String apiKey) {
		String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
		return new GeminiClient(new GeminiProperties(apiKey, "test-model", "test-fallback", baseUrl,
				Duration.ofSeconds(1), Duration.ofMillis(10)), json);
	}

	private void replyWithAnswer(String text) {
		replies.add(new Reply(200, json.writeValueAsString(Map.of("candidates", List.of(Map.of(
				"finishReason", "STOP",
				"content", Map.of("parts", List.of(Map.of("text", text))))))), 0));
	}

	private void handle(HttpExchange exchange) throws IOException {
		requests.add(json.readTree(exchange.getRequestBody().readAllBytes()));
		apiKeys.add(String.valueOf(exchange.getRequestHeaders().getFirst("x-goog-api-key")));
		urls.add(exchange.getRequestURI().toString());
		Reply reply = replies.remove();
		try {
			Thread.sleep(reply.delayMillis());
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		byte[] body = reply.body().getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().set("Content-Type", "application/json");
		exchange.sendResponseHeaders(reply.status(), body.length);
		exchange.getResponseBody().write(body);
		exchange.close();
	}
}
