package dev.hintcoach.integration;

/** The AI answered, but the answer breaks our rules. Used only inside this package, to trigger a retry. */
class InvalidAiResponseException extends RuntimeException {

	InvalidAiResponseException(String reason) {
		super(reason);
	}
}
