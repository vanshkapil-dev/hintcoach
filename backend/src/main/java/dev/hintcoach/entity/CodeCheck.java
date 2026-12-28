package dev.hintcoach.entity;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Metadata of one code check. It has no field for the code, so the code cannot be saved by mistake. */
@Entity
@Table(name = "code_check_history")
public class CodeCheck {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long userId;

	private Long problemId;

	@Enumerated(EnumType.STRING)
	private ProgrammingLanguage language;

	private String timeComplexity;

	private String spaceComplexity;

	private int issueCount;

	private Instant createdAt;

	protected CodeCheck() {
	}

	public CodeCheck(Long userId, Long problemId, ProgrammingLanguage language, String timeComplexity,
			String spaceComplexity, int issueCount, Instant createdAt) {
		this.userId = userId;
		this.problemId = problemId;
		this.language = language;
		this.timeComplexity = timeComplexity;
		this.spaceComplexity = spaceComplexity;
		this.issueCount = issueCount;
		this.createdAt = createdAt;
	}
}
