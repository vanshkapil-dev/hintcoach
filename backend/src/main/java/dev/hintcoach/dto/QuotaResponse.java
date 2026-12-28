package dev.hintcoach.dto;

import java.time.Instant;

public record QuotaResponse(int hintsRemaining, int hintsLimit, int codeChecksRemaining, int codeChecksLimit,
		Instant resetsAt) {
}
