package dev.hintcoach.dto;

import java.util.List;

public record CodeCheckResponse(String timeComplexity, String spaceComplexity, List<String> bugs,
		List<String> edgeCases, List<String> suggestions, QuotaResponse quota) {
}
