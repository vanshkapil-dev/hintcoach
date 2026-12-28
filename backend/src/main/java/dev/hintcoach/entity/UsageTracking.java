package dev.hintcoach.entity;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** What one user used on one UTC day. */
@Entity
@Table(name = "usage_tracking")
public class UsageTracking {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	private Long userId;

	private LocalDate usageDate;

	private int hintsUsed;

	private int codeChecksUsed;

	protected UsageTracking() {
	}

	public LocalDate getUsageDate() {
		return usageDate;
	}

	public int getHintsUsed() {
		return hintsUsed;
	}

	public int getCodeChecksUsed() {
		return codeChecksUsed;
	}
}
