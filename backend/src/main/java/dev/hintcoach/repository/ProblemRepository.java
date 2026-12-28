package dev.hintcoach.repository;

import java.time.Instant;
import java.util.Optional;

import dev.hintcoach.entity.DsaPattern;
import dev.hintcoach.entity.Problem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;

public interface ProblemRepository extends JpaRepository<Problem, Long> {

	Optional<Problem> findBySlugAndContentHash(String slug, String contentHash);

	/** Safe when two requests arrive together: the second insert simply does nothing. */
	@Modifying
	@NativeQuery("""
			INSERT INTO problems (slug, content_hash, title, difficulty, created_at)
			VALUES (:slug, :contentHash, :title, :difficulty, :now)
			ON CONFLICT (slug, content_hash) DO NOTHING
			""")
	void insertIfAbsent(String slug, String contentHash, String title, String difficulty, Instant now);

	@Modifying
	@Query("update Problem p set p.pattern = :pattern where p.id = :id and p.pattern is null")
	void setPatternIfMissing(Long id, DsaPattern pattern);
}
