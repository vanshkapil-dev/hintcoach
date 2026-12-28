package dev.hintcoach.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import dev.hintcoach.entity.DsaPattern;
import dev.hintcoach.entity.UserProblemProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;

public interface UserProblemProgressRepository extends JpaRepository<UserProblemProgress, Long> {

	Optional<UserProblemProgress> findByUserIdAndProblemId(Long userId, Long problemId);

	/** Creates the row on first use. Later calls only refresh the time of last activity. */
	@Modifying
	@NativeQuery("""
			INSERT INTO user_problem_progress (user_id, problem_id, hints_unlocked, created_at, updated_at)
			VALUES (:userId, :problemId, 0, :now, :now)
			ON CONFLICT (user_id, problem_id) DO UPDATE SET updated_at = excluded.updated_at
			""")
	void touch(Long userId, Long problemId, Instant now);

	/**
	 * Moves the user up exactly one level. Returns 1 if this call did it, or 0 if a parallel duplicate
	 * request already did.
	 */
	@Modifying
	@Query("""
			update UserProblemProgress p set p.hintsUnlocked = :level, p.updatedAt = :now
			where p.userId = :userId and p.problem.id = :problemId and p.hintsUnlocked = :level - 1
			""")
	int unlockLevel(Long userId, Long problemId, int level, Instant now);

	@Query("select count(distinct p.problem.slug) from UserProblemProgress p where p.userId = :userId")
	long countProblems(Long userId);

	/** For example: 5 problems stopped at level 1, 2 problems went to level 3. */
	@Query("""
			select p.hintsUnlocked as level, count(p) as problems from UserProblemProgress p
			where p.userId = :userId and p.hintsUnlocked > 0
			group by p.hintsUnlocked
			""")
	List<LevelRow> countByHighestLevel(Long userId);

	/**
	 * Hints per pattern, weakest pattern first. A problem the user is still solving today is left out
	 * until Hint 3 is open, because showing its pattern here would be a spoiler.
	 */
	@Query("""
			select p.problem.pattern as pattern, sum(p.hintsUnlocked) as hints, count(p) as problems
			from UserProblemProgress p
			where p.userId = :userId and p.hintsUnlocked > 0 and p.problem.pattern is not null
			  and (p.hintsUnlocked = 3 or p.updatedAt < :startOfToday)
			group by p.problem.pattern
			order by sum(p.hintsUnlocked) desc, p.problem.pattern
			""")
	List<PatternRow> sumHintsByPattern(Long userId, Instant startOfToday);

	interface LevelRow {

		int getLevel();

		long getProblems();
	}

	interface PatternRow {

		DsaPattern getPattern();

		long getHints();

		long getProblems();
	}
}
