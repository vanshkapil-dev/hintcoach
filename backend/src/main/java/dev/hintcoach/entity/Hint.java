package dev.hintcoach.entity;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One cached hint. Shared by every user who asks about the same problem. */
@Entity
@Table(name = "hints")
public class Hint {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long problemId;

	private int level;

	private String content;

	private String model;

	private Instant createdAt;

	protected Hint() {
	}

	public Hint(Long problemId, int level, String content, String model, Instant createdAt) {
		this.problemId = problemId;
		this.level = level;
		this.content = content;
		this.model = model;
		this.createdAt = createdAt;
	}

	public int getLevel() {
		return level;
	}

	public String getContent() {
		return content;
	}
}
