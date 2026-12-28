package dev.hintcoach.integration;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import dev.hintcoach.entity.DsaPattern;

/**
 * The prompt asks the AI not to reveal code, but an AI can ignore a prompt. This class checks every
 * answer before we save it or show it. The code check uses simple text rules: it catches code blocks,
 * loops, function definitions and assignments, but it cannot catch every possible spoiler.
 */
final class AiResponseValidator {

	private static final int MAX_HINT_LENGTH = 1500;
	private static final int MAX_COMPLEXITY_LENGTH = 100;
	private static final int MAX_ITEM_LENGTH = 500;
	private static final int MAX_ITEMS = 5;

	private static final List<Pattern> CODE_PATTERNS = List.of(
			Pattern.compile("```"),
			// a line that ends like code:  x = foo(y);   or   while (true) {
			Pattern.compile("(?m)^.*[=(].*;\\s*$"),
			Pattern.compile("(?m)\\{\\s*$"),
			// for (int i = 0; i < n; i++)   while (left < right)
			Pattern.compile("\\b(for|while)\\s*\\([^)]*[<>=;:]"),
			// for i in range(n):
			Pattern.compile("\\bin\\s+range\\s*\\("),
			// def solve(   function twoSum(   public int[] twoSum(
			Pattern.compile("\\b(def|function|public|private|static|void)\\s+[\\w<>\\[\\], ]+\\("),
			// count += 1   mid := 0
			Pattern.compile("\\w\\s*(\\+=|-=|\\*=|:=)\\s*\\w"),
			// dp[i] = dp[i - 1] + dp[i - 2]
			Pattern.compile("\\w\\[[^\\]]+\\]\\s*=[^=]"),
			Pattern.compile("(?m)^\\s*(#include|import |return\\s+\\w+\\s*;)"),
			Pattern.compile("System\\.out|console\\.log|\\bprint(ln)?\\("));

	/** Patterns whose name alone gives the approach away, so Hint 1 must not say it. */
	private static final Set<DsaPattern> TECHNIQUES = Set.of(DsaPattern.TWO_POINTERS, DsaPattern.SLIDING_WINDOW,
			DsaPattern.BINARY_SEARCH, DsaPattern.DYNAMIC_PROGRAMMING, DsaPattern.GREEDY, DsaPattern.BACKTRACKING,
			DsaPattern.BIT_MANIPULATION);

	private AiResponseValidator() {
	}

	static void validate(GeneratedHints hints) {
		if (hints.pattern() == null) {
			throw new InvalidAiResponseException("pattern is missing");
		}
		requireText("level1", hints.level1(), MAX_HINT_LENGTH);
		requireText("level2", hints.level2(), MAX_HINT_LENGTH);
		requireText("level3", hints.level3(), MAX_HINT_LENGTH);
		if (hints.level1().equals(hints.level2()) || hints.level2().equals(hints.level3())) {
			throw new InvalidAiResponseException("two levels are the same");
		}
		if (TECHNIQUES.contains(hints.pattern()) && namesPattern(hints.level1(), hints.pattern())) {
			throw new InvalidAiResponseException("level1 names the pattern");
		}
	}

	static void validate(CodeAnalysis analysis) {
		requireText("timeComplexity", analysis.timeComplexity(), MAX_COMPLEXITY_LENGTH);
		requireText("spaceComplexity", analysis.spaceComplexity(), MAX_COMPLEXITY_LENGTH);
		requireItems("bugs", analysis.bugs());
		requireItems("edgeCases", analysis.edgeCases());
		requireItems("suggestions", analysis.suggestions());
	}

	private static void requireItems(String name, List<String> items) {
		if (items == null || items.size() > MAX_ITEMS) {
			throw new InvalidAiResponseException(name + " is missing or too long");
		}
		for (String item : items) {
			requireText(name, item, MAX_ITEM_LENGTH);
		}
	}

	private static void requireText(String name, String text, int maxLength) {
		if (text == null || text.isBlank()) {
			throw new InvalidAiResponseException(name + " is empty");
		}
		if (text.length() > maxLength) {
			throw new InvalidAiResponseException(name + " is too long");
		}
		if (containsCode(text)) {
			throw new InvalidAiResponseException(name + " contains code");
		}
	}

	static boolean containsCode(String text) {
		return CODE_PATTERNS.stream().anyMatch(pattern -> pattern.matcher(text).find());
	}

	private static boolean namesPattern(String text, DsaPattern pattern) {
		// "binary search tree" is a data structure, not a spoiler for the binary search technique.
		String normalized = text.toLowerCase(Locale.ROOT).replace('-', ' ').replace('_', ' ')
				.replace("binary search tree", "");
		return normalized.contains(pattern.getLabel().toLowerCase(Locale.ROOT));
	}
}
