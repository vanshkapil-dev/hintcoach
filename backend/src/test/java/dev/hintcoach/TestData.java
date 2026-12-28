package dev.hintcoach;

import java.util.List;
import java.util.UUID;

import dev.hintcoach.dto.ProblemRequest;
import dev.hintcoach.entity.Difficulty;
import dev.hintcoach.entity.DsaPattern;
import dev.hintcoach.integration.CodeAnalysis;
import dev.hintcoach.integration.GeneratedHints;

public final class TestData {

	public static final String MODEL = "test-model";

	public static final GeneratedHints HINTS = new GeneratedHints(DsaPattern.HASHING,
			"Notice what you need to know about earlier numbers.",
			"While reading the numbers once, remember what you have seen.",
			"This is Hashing.\nFirst, keep the seen values.\nThen, look for the missing part.");

	public static final CodeAnalysis ANALYSIS = new CodeAnalysis("O(n^2)", "O(1)",
			List.of("The inner loop can use the same element twice."), List.of("An array with duplicates."),
			List.of("Do you need to look at every pair?"));

	private TestData() {
	}

	/** A problem nobody used before, so tests do not share cached hints. */
	public static ProblemRequest newProblem() {
		return problem("test-" + UUID.randomUUID());
	}

	public static ProblemRequest problem(String slug) {
		return new ProblemRequest(slug, "Test Problem", Difficulty.EASY, "Find two numbers that add up to a target.",
				"2 <= n <= 10^4", "Input: nums = [2,7], target = 9");
	}
}
