package dev.hintcoach.dto;

import dev.hintcoach.entity.Difficulty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The problem the user is looking at. The description, constraints and examples are used in memory to
 * talk to the AI. They are never saved.
 */
public record ProblemRequest(
		@NotBlank @Size(max = 200)
		@Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*", message = "is not a LeetCode problem slug") String slug,
		@NotBlank @Size(max = 300) String title,
		@NotNull Difficulty difficulty,
		@NotBlank @Size(max = 20_000) String description,
		@Size(max = 5_000) String constraints,
		@Size(max = 10_000) String examples) {
}
