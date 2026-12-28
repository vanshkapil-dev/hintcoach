package dev.hintcoach.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code hintcoach.limits.*}. */
@ConfigurationProperties("hintcoach.limits")
public record LimitProperties(
		int hintsPerDay,
		int codeChecksPerDay,
		int requestsPerMinute,
		int authRequestsPerMinute,
		int maxRequestBytes) {
}
