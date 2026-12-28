package dev.hintcoach.entity;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** How many hint levels one user has unlocked on one problem. */
@Entity
@Table(name = "user_problem_progress")
public class UserProblemProgress {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long userId;

	/** LAZY: the problem is loaded only if we actually use it. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "problem_id")
	private Problem problem;

	private int hintsUnlocked;

	private Instant createdAt;

	private Instant updatedAt;

	protected UserProblemProgress() {
	}

	public int getHintsUnlocked() {
		return hintsUnlocked;
	}
}
