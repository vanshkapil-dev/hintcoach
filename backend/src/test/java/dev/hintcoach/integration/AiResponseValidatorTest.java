package dev.hintcoach.integration;

import java.util.Collections;
import java.util.List;

import dev.hintcoach.TestData;
import dev.hintcoach.entity.DsaPattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiResponseValidatorTest {

	@ParameterizedTest
	@ValueSource(strings = {
			"```java\nreturn 1;\n```",
			"for (int i = 0; i < n; i++) sum += i;",
			"while (left < right) move the pointers",
			"for i in range(n): check it",
			"def two_sum(nums, target):",
			"public int[] twoSum(int[] nums, int target) {",
			"function solve(nums) returns the answer",
			"dp[i] = dp[i - 1] + dp[i - 2]",
			"count += 1",
			"int left = 0;",
			"map.put(nums[i], i);",
			"System.out.println(x)",
	})
	void findsCode(String text) {
		assertThat(AiResponseValidator.containsCode(text)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = {
			"Return the pair as soon as you find it (the order does not matter).",
			"Look at nums[i] and think about what is still missing.",
			"What happens when nums = [3, 3] and target = 6?",
			"For each number (from left to right), ask what you have seen before.",
			"The time is O(n log n) because of sorting; the rest is linear.",
			"Your C++ solution may overflow for large inputs.",
			"1. Sort the intervals by start.\n2. Merge the ones that overlap.",
			"While the window is too big, shrink it from the left.",
	})
	void allowsPlainEnglish(String text) {
		assertThat(AiResponseValidator.containsCode(text)).isFalse();
	}

	@Test
	void acceptsGoodAnswers() {
		assertThatCode(() -> AiResponseValidator.validate(TestData.HINTS)).doesNotThrowAnyException();
		assertThatCode(() -> AiResponseValidator.validate(TestData.ANALYSIS)).doesNotThrowAnyException();
	}

	@Test
	void rejectsIncompleteHints() {
		assertInvalid(new GeneratedHints(null, "a", "b", "c"), "pattern is missing");
		assertInvalid(new GeneratedHints(DsaPattern.STACK, "a", " ", "c"), "level2 is empty");
		assertInvalid(new GeneratedHints(DsaPattern.STACK, "a", "b", null), "level3 is empty");
		assertInvalid(new GeneratedHints(DsaPattern.STACK, "a", "a", "c"), "two levels are the same");
		assertInvalid(new GeneratedHints(DsaPattern.STACK, "a", "b", "c".repeat(1501)), "level3 is too long");
	}

	@Test
	void rejectsFirstHintThatNamesTheTechnique() {
		assertInvalid(new GeneratedHints(DsaPattern.TWO_POINTERS, "This is TWO_POINTERS.", "b", "c"),
				"level1 names the pattern");
		assertInvalid(new GeneratedHints(DsaPattern.SLIDING_WINDOW, "Use a sliding-window.", "b", "c"),
				"level1 names the pattern");
	}

	@Test
	void binarySearchTreeInFirstHintIsNotASpoiler() {
		GeneratedHints hints = new GeneratedHints(DsaPattern.BINARY_SEARCH,
				"What is special about the order in a binary search tree?", "b", "c");
		assertThatCode(() -> AiResponseValidator.validate(hints)).doesNotThrowAnyException();
	}

	@Test
	void rejectsCodeInAnalysis() {
		CodeAnalysis analysis = new CodeAnalysis("O(n)", "O(1)", List.of("Write int left = 1; instead"), List.of(),
				List.of("Use this:\nint left = 1;"));
		assertThatThrownBy(() -> AiResponseValidator.validate(analysis)).hasMessageContaining("contains code");
	}

	@Test
	void rejectsMissingOrTooManyItems() {
		assertThatThrownBy(() -> AiResponseValidator.validate(
				new CodeAnalysis("O(n)", "O(1)", null, List.of(), List.of())))
				.hasMessage("bugs is missing or too long");
		assertThatThrownBy(() -> AiResponseValidator.validate(
				new CodeAnalysis("O(n)", "O(1)", List.of(), Collections.nCopies(6, "x"), List.of())))
				.hasMessage("edgeCases is missing or too long");
	}

	private static void assertInvalid(GeneratedHints hints, String reason) {
		assertThatThrownBy(() -> AiResponseValidator.validate(hints))
				.isInstanceOf(InvalidAiResponseException.class)
				.hasMessage(reason);
	}
}
