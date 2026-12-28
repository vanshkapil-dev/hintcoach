package dev.hintcoach.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import dev.hintcoach.TestData;
import dev.hintcoach.dto.HintRequest;
import dev.hintcoach.dto.HintResponse;
import dev.hintcoach.dto.ProblemRequest;
import dev.hintcoach.entity.Hint;
import dev.hintcoach.entity.Problem;
import dev.hintcoach.exception.ApiException;
import dev.hintcoach.exception.ErrorCode;
import dev.hintcoach.integration.AiAnswer;
import dev.hintcoach.integration.GeminiClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Tests only the decisions of HintService. Everything around it is a mock. */
@ExtendWith(MockitoExtension.class)
class HintServiceTest {

	private static final Long USER = 1L;
	private static final Long PROBLEM = 10L;
	private static final LocalDate DAY = LocalDate.of(2026, 1, 1);
	private static final ProblemRequest STATEMENT = TestData.problem("two-sum");
	private static final List<Hint> STORED = List.of(hint(1, "one"), hint(2, "two"), hint(3, "three"));

	@Mock
	ProblemService problemService;
	@Mock
	ProgressService progressService;
	@Mock
	UsageService usageService;
	@Mock
	HintCacheService hintCache;
	@Mock
	GeminiClient geminiClient;
	@InjectMocks
	HintService hintService;

	@BeforeEach
	void setUp() {
		Problem problem = mock(Problem.class);
		lenient().when(problem.getId()).thenReturn(PROBLEM);
		when(problemService.findOrCreate(STATEMENT)).thenReturn(problem);
		lenient().when(usageService.reserveHint(USER)).thenReturn(DAY);
	}

	@Test
	void cacheHitDoesNotCallTheAiButStillUsesQuota() {
		when(hintCache.find(PROBLEM)).thenReturn(STORED);
		when(progressService.unlockHint(USER, PROBLEM, 1)).thenReturn(true);

		HintResponse response = hintService.requestHint(USER, new HintRequest(STATEMENT, 1));

		assertThat(response.content()).isEqualTo("one");
		verify(geminiClient, never()).generateHints(any());
		verify(usageService).reserveHint(USER);
		verify(usageService, never()).refundHint(anyLong(), any());
	}

	@Test
	void cacheMissCallsTheAiAndSaves() {
		when(hintCache.find(PROBLEM)).thenReturn(List.of());
		when(geminiClient.generateHints(STATEMENT)).thenReturn(new AiAnswer<>(TestData.HINTS, "model"));
		when(hintCache.save(PROBLEM, TestData.HINTS, "model")).thenReturn(STORED);
		when(progressService.unlockHint(USER, PROBLEM, 1)).thenReturn(true);

		assertThat(hintService.requestHint(USER, new HintRequest(STATEMENT, 1)).content()).isEqualTo("one");
	}

	@Test
	void aiFailureGivesTheQuotaBackAndSavesNothing() {
		when(hintCache.find(PROBLEM)).thenReturn(List.of());
		when(geminiClient.generateHints(STATEMENT)).thenThrow(new ApiException(ErrorCode.AI_UNAVAILABLE, "down"));

		assertThatThrownBy(() -> hintService.requestHint(USER, new HintRequest(STATEMENT, 1))).hasMessage("down");

		verify(usageService).refundHint(USER, DAY);
		verify(hintCache, never()).save(any(), any(), any());
		verify(progressService, never()).unlockHint(any(), any(), anyInt());
	}

	@Test
	void duplicateRequestGetsItsQuotaBack() {
		when(hintCache.find(PROBLEM)).thenReturn(STORED);
		when(progressService.unlockHint(USER, PROBLEM, 1)).thenReturn(false);

		assertThat(hintService.requestHint(USER, new HintRequest(STATEMENT, 1)).content()).isEqualTo("one");

		verify(usageService).refundHint(USER, DAY);
	}

	@Test
	void openingAnUnlockedHintAgainIsFree() {
		when(progressService.hintsUnlocked(USER, PROBLEM)).thenReturn(2);
		when(hintCache.find(PROBLEM)).thenReturn(STORED);

		assertThat(hintService.requestHint(USER, new HintRequest(STATEMENT, 2)).content()).isEqualTo("two");

		verify(usageService, never()).reserveHint(any());
	}

	@Test
	void levelsCannotBeSkipped() {
		when(progressService.hintsUnlocked(USER, PROBLEM)).thenReturn(1);

		assertThatThrownBy(() -> hintService.requestHint(USER, new HintRequest(STATEMENT, 3)))
				.isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCode()).isEqualTo(ErrorCode.HINT_LOCKED))
				.hasMessage("Open hint 2 first.");

		verify(usageService, never()).reserveHint(any());
	}

	private static Hint hint(int level, String content) {
		return new Hint(PROBLEM, level, content, "model", Instant.EPOCH);
	}
}
