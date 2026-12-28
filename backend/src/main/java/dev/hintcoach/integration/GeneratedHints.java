package dev.hintcoach.integration;

import dev.hintcoach.entity.DsaPattern;

/** The JSON that Gemini returns for hints. All three levels come from one call. */
public record GeneratedHints(DsaPattern pattern, String level1, String level2, String level3) {
}
