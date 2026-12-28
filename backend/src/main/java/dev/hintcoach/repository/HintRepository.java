package dev.hintcoach.repository;

import java.time.Instant;
import java.util.List;

import dev.hintcoach.entity.Hint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;

public interface HintRepository extends JpaRepository<Hint, Long> {

	List<Hint> findByProblemIdOrderByLevel(Long problemId);

	/** If another server saved this hint first, keep that one. */
	@Modifying
	@NativeQuery("""
			INSERT INTO hints (problem_id, level, content, model, created_at)
			VALUES (:problemId, :level, :content, :model, :now)
			ON CONFLICT (problem_id, level) DO NOTHING
			""")
	void insertIfAbsent(Long problemId, int level, String content, String model, Instant now);
}
