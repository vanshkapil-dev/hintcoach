package dev.hintcoach.dto;

import java.time.LocalDate;
import java.util.List;

public record ProgressResponse(
		long problemsAttempted,
		long hintsRequested,
		long codeChecks,
		List<LevelCount> hintsByLevel,
		List<PatternStat> patterns,
		List<DailyActivity> dailyActivity) {

	public record LevelCount(int level, long count) {
	}

	/** {@code hints} = hints used on problems of this pattern. */
	public record PatternStat(String pattern, long hints, long problems) {
	}

	public record DailyActivity(LocalDate date, int hints, int codeChecks) {
	}
}
