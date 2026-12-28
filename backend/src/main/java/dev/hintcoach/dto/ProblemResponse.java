package dev.hintcoach.dto;

import java.util.List;

import dev.hintcoach.entity.Difficulty;

/** What this user already unlocked. {@code pattern} stays null until Hint 3 is open. */
public record ProblemResponse(String slug, String title, Difficulty difficulty, String pattern, List<HintDto> hints) {
}
