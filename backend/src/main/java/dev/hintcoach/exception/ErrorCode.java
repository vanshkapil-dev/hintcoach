package dev.hintcoach.exception;

import org.springframework.http.HttpStatus;

/** Every error the API can return. The extension uses the name to decide what to show. */
public enum ErrorCode {

	VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
	MALFORMED_REQUEST(HttpStatus.BAD_REQUEST),
	UNAUTHORIZED(HttpStatus.UNAUTHORIZED),
	INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),
	FORBIDDEN(HttpStatus.FORBIDDEN),
	NOT_FOUND(HttpStatus.NOT_FOUND),
	EMAIL_TAKEN(HttpStatus.CONFLICT),
	HINT_LOCKED(HttpStatus.CONFLICT),
	PAYLOAD_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE),
	DAILY_LIMIT_REACHED(HttpStatus.TOO_MANY_REQUESTS),
	TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS),
	AI_INVALID_RESPONSE(HttpStatus.BAD_GATEWAY),
	AI_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE),
	AI_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

	private final HttpStatus status;

	ErrorCode(HttpStatus status) {
		this.status = status;
	}

	public HttpStatus getStatus() {
		return status;
	}
}
