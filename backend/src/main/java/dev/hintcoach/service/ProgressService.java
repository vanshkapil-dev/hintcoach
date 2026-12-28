package dev.hintcoach.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import dev.hintcoach.dto.ProgressResponse;
import dev.hintcoach.dto.ProgressResponse.DailyActivity;
import dev.hintcoach.dto.ProgressResponse.LevelCount;
import dev.hintcoach.dto.ProgressResponse.PatternStat;
import dev.hintcoach.entity.CodeCheck;
import dev.hintcoach.entity.ProgrammingLanguage;
import dev.hintcoach.entity.UsageTracking;
import dev.hintcoach.entity.UserProblemProgress;
import dev.hintcoach.integration.CodeAnalysis;
import dev.hintcoach.repository.CodeCheckRepository;
import dev.hintcoach.repository.UsageTrackingRepository;
import dev.hintcoach.repository.UserProblemProgressRepository;
import dev.hintcoach.repository.UserProblemProgressRepository.LevelRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProgressService {

	private static final int ACTIVITY_DAYS = 14;

	private final UserProblemProgressRepository progressRepository;
	private final CodeCheckRepository codeCheckRepository;
	private final UsageTrackingRepository usageRepository;
	private final Clock clock;

	public ProgressService(UserProblemProgressRepository progressRepository, CodeCheckRepository codeCheckRepository,
			UsageTrackingRepository usageRepository, Clock clock) {
		this.progressRepository = progressRepository;
		this.codeCheckRepository = codeCheckRepository;
		this.usageRepository = usageRepository;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public int hintsUnlocked(Long userId, Long problemId) {
		return progressRepository.findByUserIdAndProblemId(userId, problemId)
				.map(UserProblemProgress::getHintsUnlocked)
				.orElse(0);
	}

	/** Returns true only for the one request that really moved the user to this level. */
	@Transactional
	public boolean unlockHint(Long userId, Long problemId, int level) {
		Instant now = clock.instant();
		progressRepository.touch(userId, problemId, now);
		return progressRepository.unlockLevel(userId, problemId, level, now) == 1;
	}

	@Transactional
	public void recordCodeCheck(Long userId, Long problemId, ProgrammingLanguage language, CodeAnalysis analysis) {
		Instant now = clock.instant();
		progressRepository.touch(userId, problemId, now);
		codeCheckRepository.save(new CodeCheck(userId, problemId, language, analysis.timeComplexity(),
				analysis.spaceComplexity(), analysis.issueCount(), now));
	}

	@Transactional(readOnly = true)
	public ProgressResponse getProgress(Long userId) {
		LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
		List<LevelRow> levels = progressRepository.countByHighestLevel(userId);
		long hintsRequested = levels.stream().mapToLong(row -> row.getLevel() * row.getProblems()).sum();

		return new ProgressResponse(
				progressRepository.countProblems(userId),
				hintsRequested,
				codeCheckRepository.countByUserId(userId),
				hintsByLevel(levels),
				patterns(userId, today),
				dailyActivity(userId, today));
	}

	/** A user at level 3 also opened levels 1 and 2, so level 1 counts everyone who reached 1 or more. */
	private static List<LevelCount> hintsByLevel(List<LevelRow> levels) {
		return IntStream.rangeClosed(1, 3)
				.mapToObj(level -> new LevelCount(level, levels.stream()
						.filter(row -> row.getLevel() >= level)
						.mapToLong(LevelRow::getProblems)
						.sum()))
				.toList();
	}

	private List<PatternStat> patterns(Long userId, LocalDate today) {
		Instant startOfToday = today.atStartOfDay(ZoneOffset.UTC).toInstant();
		return progressRepository.sumHintsByPattern(userId, startOfToday).stream()
				.map(row -> new PatternStat(row.getPattern().getLabel(), row.getHints(), row.getProblems()))
				.toList();
	}

	/** The last 14 days, oldest first. Days without activity are included as zeros. */
	private List<DailyActivity> dailyActivity(Long userId, LocalDate today) {
		LocalDate from = today.minusDays(ACTIVITY_DAYS - 1);
		Map<LocalDate, UsageTracking> byDate = usageRepository
				.findByUserIdAndUsageDateGreaterThanEqual(userId, from).stream()
				.collect(Collectors.toMap(UsageTracking::getUsageDate, Function.identity()));
		return from.datesUntil(today.plusDays(1))
				.map(date -> {
					UsageTracking usage = byDate.get(date);
					return usage == null
							? new DailyActivity(date, 0, 0)
							: new DailyActivity(date, usage.getHintsUsed(), usage.getCodeChecksUsed());
				})
				.toList();
	}
}
