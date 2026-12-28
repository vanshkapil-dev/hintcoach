package dev.hintcoach.repository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import dev.hintcoach.EmbeddedDatabase;
import dev.hintcoach.config.LimitProperties;
import dev.hintcoach.entity.DsaPattern;
import dev.hintcoach.entity.Problem;
import dev.hintcoach.entity.User;
import dev.hintcoach.exception.ApiException;
import dev.hintcoach.service.UsageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs our SQL against real PostgreSQL. Each test is rolled back at the end. */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class RepositoryTest implements EmbeddedDatabase {

	private static final Instant NOON = Instant.parse("2026-01-10T12:00:00Z");
	private static final LocalDate DAY = LocalDate.of(2026, 1, 10);

	@Autowired
	UserRepository users;
	@Autowired
	ProblemRepository problems;
	@Autowired
	HintRepository hints;
	@Autowired
	UserProblemProgressRepository progress;
	@Autowired
	UsageTrackingRepository usage;

	private Long userId;

	@BeforeEach
	void createUser() {
		userId = users.save(new User("repo-test@example.com", "hash", NOON)).getId();
	}

	@Test
	void emailIsUnique() {
		assertThatThrownBy(() -> users.saveAndFlush(new User("repo-test@example.com", "hash", NOON)))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void reserveStopsAtTheLimitAndRefundOpensASlot() {
		assertThat(usage.reserveHint(userId, DAY, 2)).isEqualTo(1);
		assertThat(usage.reserveHint(userId, DAY, 2)).isEqualTo(1);
		assertThat(usage.reserveHint(userId, DAY, 2)).isZero();

		usage.refundHint(userId, DAY);
		assertThat(usage.reserveHint(userId, DAY, 2)).isEqualTo(1);
		assertThat(usage.reserveCodeCheck(userId, DAY, 1)).as("code checks have their own counter").isEqualTo(1);
	}

	@Test
	void limitsResetAtMidnightUtc() {
		LimitProperties limits = new LimitProperties(1, 1, 60, 20, 65536);
		UsageService beforeMidnight = usageAt("2026-01-10T23:59:59Z", limits);
		UsageService afterMidnight = usageAt("2026-01-11T00:00:00Z", limits);

		beforeMidnight.reserveHint(userId);
		assertThatThrownBy(() -> beforeMidnight.reserveHint(userId)).isInstanceOf(ApiException.class);
		assertThat(beforeMidnight.quota(userId).hintsRemaining()).isZero();
		assertThat(beforeMidnight.quota(userId).resetsAt()).isEqualTo("2026-01-11T00:00:00Z");

		assertThat(afterMidnight.quota(userId).hintsRemaining()).isEqualTo(1);
		assertThat(afterMidnight.reserveHint(userId)).isEqualTo("2026-01-11");
	}

	@Test
	void hintsAndProblemsAreNeverDuplicatedOrOverwritten() {
		Long problemId = createProblem("two-sum", null);
		problems.insertIfAbsent("two-sum", "hash", "Other title", "HARD", NOON);
		hints.insertIfAbsent(problemId, 1, "first", "model", NOON);
		hints.insertIfAbsent(problemId, 1, "second", "model", NOON);

		assertThat(problems.findBySlugAndContentHash("two-sum", "hash").orElseThrow().getTitle()).isEqualTo("Title");
		assertThat(hints.findByProblemIdOrderByLevel(problemId)).singleElement()
				.satisfies(hint -> assertThat(hint.getContent()).isEqualTo("first"));
	}

	@Test
	void unlockMovesExactlyOneLevelOnce() {
		Long problemId = createProblem("two-sum", null);
		progress.touch(userId, problemId, NOON);

		assertThat(progress.unlockLevel(userId, problemId, 2, NOON)).as("cannot skip level 1").isZero();
		assertThat(progress.unlockLevel(userId, problemId, 1, NOON)).isEqualTo(1);
		assertThat(progress.unlockLevel(userId, problemId, 1, NOON)).as("second try").isZero();
	}

	@Test
	void patternStatisticsHideProblemsStillInProgressToday() {
		Instant yesterday = NOON.minusSeconds(86_400);
		openHints(createProblem("old", DsaPattern.GRAPHS), 1, yesterday);
		openHints(createProblem("today-open", DsaPattern.GREEDY), 2, NOON);
		openHints(createProblem("today-done", DsaPattern.STACK), 3, NOON);

		var rows = progress.sumHintsByPattern(userId, DAY.atStartOfDay(ZoneOffset.UTC).toInstant());

		assertThat(rows).extracting(row -> row.getPattern() + ":" + row.getHints())
				.containsExactly("STACK:3", "GRAPHS:1");
	}

	private UsageService usageAt(String time, LimitProperties limits) {
		return new UsageService(usage, limits, Clock.fixed(Instant.parse(time), ZoneOffset.UTC));
	}

	private Long createProblem(String slug, DsaPattern pattern) {
		problems.insertIfAbsent(slug, "hash", "Title", "EASY", NOON);
		Problem problem = problems.findBySlugAndContentHash(slug, "hash").orElseThrow();
		if (pattern != null) {
			problems.setPatternIfMissing(problem.getId(), pattern);
		}
		return problem.getId();
	}

	private void openHints(Long problemId, int levels, Instant when) {
		progress.touch(userId, problemId, when);
		for (int level = 1; level <= levels; level++) {
			progress.unlockLevel(userId, problemId, level, when);
		}
	}
}
