package dev.hintcoach.integration;

import java.util.List;

/** The JSON that Gemini returns for a code check. */
public record CodeAnalysis(String timeComplexity, String spaceComplexity, List<String> bugs,
		List<String> edgeCases, List<String> suggestions) {

	public int issueCount() {
		return bugs.size() + edgeCases.size();
	}
}
