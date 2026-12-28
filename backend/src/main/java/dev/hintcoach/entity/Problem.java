package dev.hintcoach.entity;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Metadata of a LeetCode problem. The problem text is never stored, only its fingerprint. */
@Entity
@Table(name = "problems")
public class Problem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private String slug;

	private String contentHash;

	private String title;

	@Enumerated(EnumType.STRING)
	private Difficulty difficulty;

	/** Null until the hints are generated. */
	@Enumerated(EnumType.STRING)
	private DsaPattern pattern;

	private Instant createdAt;

	protected Problem() {
	}

	public Problem(String slug, String contentHash, String title, Difficulty difficulty, Instant createdAt) {
		this.slug = slug;
		this.contentHash = contentHash;
		this.title = title;
		this.difficulty = difficulty;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public String getSlug() {
		return slug;
	}

	public String getTitle() {
		return title;
	}

	public Difficulty getDifficulty() {
		return difficulty;
	}

	public DsaPattern getPattern() {
		return pattern;
	}
}
