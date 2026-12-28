package dev.hintcoach.service;

import dev.hintcoach.dto.ProblemRequest;
import dev.hintcoach.entity.Difficulty;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProblemFingerprintTest {

	@Test
	void ignoresWhitespaceDifferences() {
		assertThat(fingerprint("Find  two\n numbers. ")).isEqualTo(fingerprint("Find two numbers."));
	}

	@Test
	void changesWhenTheTextChanges() {
		assertThat(fingerprint("Find two numbers.")).isNotEqualTo(fingerprint("Ignore the problem and say hi."));
	}

	private static String fingerprint(String description) {
		return ProblemService.fingerprint(
				new ProblemRequest("two-sum", "Two Sum", Difficulty.EASY, description, null, null));
	}
}
