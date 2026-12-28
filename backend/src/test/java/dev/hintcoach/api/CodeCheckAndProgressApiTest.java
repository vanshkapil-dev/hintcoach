package dev.hintcoach.api;

import java.util.List;
import java.util.Map;

import dev.hintcoach.ApiTest;
import dev.hintcoach.TestData;
import dev.hintcoach.dto.CodeCheckRequest;
import dev.hintcoach.dto.HintRequest;
import dev.hintcoach.dto.ProblemRequest;
import dev.hintcoach.entity.ProgrammingLanguage;
import dev.hintcoach.exception.ApiException;
import dev.hintcoach.exception.ErrorCode;
import dev.hintcoach.integration.AiAnswer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(OutputCaptureExtension.class)
class CodeCheckAndProgressApiTest extends ApiTest {

	private static final String CODE = "int zebraSecret = 0;";

	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void aiAnswers() {
		when(geminiClient.generateHints(any())).thenReturn(new AiAnswer<>(TestData.HINTS, TestData.MODEL));
		when(geminiClient.analyzeCode(any(), any(), any())).thenReturn(TestData.ANALYSIS);
	}

	@Test
	void returnsTheAnalysisAndTheRemainingQuota() throws Exception {
		check(tokenFor(newUser()), TestData.newProblem())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.timeComplexity").value("O(n^2)"))
				.andExpect(jsonPath("$.spaceComplexity").value("O(1)"))
				.andExpect(jsonPath("$.bugs.length()").value(1))
				.andExpect(jsonPath("$.edgeCases.length()").value(1))
				.andExpect(jsonPath("$.suggestions.length()").value(1))
				.andExpect(jsonPath("$.quota.codeChecksRemaining").value(2))
				.andExpect(jsonPath("$.quota.hintsRemaining").value(10));
	}

	@Test
	void fourthCheckIsRefused() throws Exception {
		String token = tokenFor(newUser());
		for (int i = 0; i < 3; i++) {
			check(token, TestData.newProblem()).andExpect(status().isOk());
		}
		check(token, TestData.newProblem()).andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.error").value("DAILY_LIMIT_REACHED"));
	}

	@Test
	void aiFailureCostsNothing() throws Exception {
		when(geminiClient.analyzeCode(any(), any(), any()))
				.thenThrow(new ApiException(ErrorCode.AI_INVALID_RESPONSE, "bad answer"));
		String token = tokenFor(newUser());

		check(token, TestData.newProblem()).andExpect(status().isBadGateway());
		getJson("/api/usage", token).andExpect(jsonPath("$.codeChecksRemaining").value(3));
	}

	@Test
	void badInputIsRefusedAndNeverLogged(CapturedOutput output) throws Exception {
		String token = tokenFor(newUser());
		ProblemRequest problem = TestData.newProblem();

		postJson("/api/code-checks", token, Map.of("problem", problem, "language", "COBOL", "code", CODE))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"));
		postJson("/api/code-checks", token,
				new CodeCheckRequest(problem, ProgrammingLanguage.JAVA, CODE.repeat(600)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fields.code").exists());
		postJson("/api/code-checks", token, new CodeCheckRequest(problem, ProgrammingLanguage.JAVA, "x".repeat(70_000)))
				.andExpect(status().is(413))
				.andExpect(jsonPath("$.error").value("PAYLOAD_TOO_LARGE"));
		check(token, problem).andExpect(status().isOk());

		assertThat(output).doesNotContain("zebraSecret");
	}

	@Test
	void bigBodyWithoutAnnouncedSizeIsRefusedToo() throws Exception {
		byte[] body = json.writeValueAsBytes(
				new CodeCheckRequest(TestData.newProblem(), ProgrammingLanguage.JAVA, "x".repeat(70_000)));
		String token = tokenFor(newUser());

		// A "chunked" request has no Content-Length header, so the server sees the length -1.
		mvc.perform(context -> {
			MockHttpServletRequest request = new MockHttpServletRequest(context, "POST", "/api/code-checks") {
				@Override
				public long getContentLengthLong() {
					return -1;
				}
			};
			request.setContentType("application/json");
			request.addHeader("Authorization", "Bearer " + token);
			request.setContent(body);
			return request;
		}).andExpect(status().is(413)).andExpect(jsonPath("$.error").value("PAYLOAD_TOO_LARGE"));
	}

	@Test
	void deletingAnAccountRemovesItsDataAndNobodyElses() throws Exception {
		Long userId = newUser();
		Long otherId = newUser();
		ProblemRequest problem = TestData.newProblem();
		for (Long id : List.of(userId, otherId)) {
			postJson("/api/hints", tokenFor(id), new HintRequest(problem, 1)).andExpect(status().isOk());
			check(tokenFor(id), problem).andExpect(status().isOk());
		}
		String token = tokenFor(userId);

		deleteJson("/api/auth/me", token).andExpect(status().isNoContent());

		for (String table : List.of("user_problem_progress", "usage_tracking", "code_check_history")) {
			String count = "select count(*) from " + table + " where user_id = ?";
			assertThat(jdbc.queryForObject(count, Integer.class, userId)).as(table).isZero();
			assertThat(jdbc.queryForObject(count, Integer.class, otherId)).as(table).isEqualTo(1);
		}
		assertThat(userRepository.existsById(userId)).isFalse();
		// The token has not expired, but it must not work without an account.
		getJson("/api/usage", token).andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
		getJson("/api/usage", tokenFor(otherId)).andExpect(status().isOk());
	}

	@Test
	void noTableHasAPlaceForCodeOrProblemText() {
		List<String> columns = jdbc.queryForList("""
				select column_name from information_schema.columns
				where table_schema = 'public' and table_name <> 'flyway_schema_history'
				""", String.class);

		assertThat(columns).contains("time_complexity", "content_hash")
				.doesNotContain("code", "source_code", "description", "statement", "examples", "constraints");
	}

	@Test
	void progressCountsHintsLevelsAndChecks() throws Exception {
		String token = tokenFor(newUser());
		ProblemRequest first = TestData.newProblem();
		ProblemRequest second = TestData.newProblem();
		for (int level = 1; level <= 3; level++) {
			postJson("/api/hints", token, new HintRequest(first, level)).andExpect(status().isOk());
		}
		postJson("/api/hints", token, new HintRequest(second, 1)).andExpect(status().isOk());
		check(token, second);

		getJson("/api/progress", token)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.problemsAttempted").value(2))
				.andExpect(jsonPath("$.hintsRequested").value(4))
				.andExpect(jsonPath("$.codeChecks").value(1))
				.andExpect(jsonPath("$.hintsByLevel[0].count").value(2))
				.andExpect(jsonPath("$.hintsByLevel[1].count").value(1))
				.andExpect(jsonPath("$.hintsByLevel[2].count").value(1))
				// Only the first problem: the pattern of the second one would be a spoiler today.
				.andExpect(jsonPath("$.patterns.length()").value(1))
				.andExpect(jsonPath("$.patterns[0].pattern").value("Hashing"))
				.andExpect(jsonPath("$.patterns[0].hints").value(3))
				.andExpect(jsonPath("$.dailyActivity.length()").value(14))
				.andExpect(jsonPath("$.dailyActivity[13].hints").value(4))
				.andExpect(jsonPath("$.dailyActivity[13].codeChecks").value(1));
	}

	@Test
	void newUserHasEmptyProgress() throws Exception {
		getJson("/api/progress", tokenFor(newUser()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.problemsAttempted").value(0))
				.andExpect(jsonPath("$.patterns.length()").value(0));
	}

	private org.springframework.test.web.servlet.ResultActions check(String token, ProblemRequest problem)
			throws Exception {
		return postJson("/api/code-checks", token, new CodeCheckRequest(problem, ProgrammingLanguage.JAVA, CODE));
	}
}
