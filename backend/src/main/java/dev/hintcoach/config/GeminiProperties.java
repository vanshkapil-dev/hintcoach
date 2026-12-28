package dev.hintcoach.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Settings under {@code hintcoach.gemini.*}. */
@ConfigurationProperties("hintcoach.gemini")
public record GeminiProperties(String apiKey, String model, String fallbackModel, String baseUrl, Duration timeout,
		Duration retryDelay) {

	/** Records print every field by default. This keeps the API key out of logs. */
	@Override
	public String toString() {
		return "GeminiProperties[model=" + model + ", fallbackModel=" + fallbackModel + "]";
	}
}
