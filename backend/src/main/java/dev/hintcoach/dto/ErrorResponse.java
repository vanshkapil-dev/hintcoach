package dev.hintcoach.dto;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.hintcoach.exception.ErrorCode;

/** The one error format of the API. {@code fields} is present only for validation errors. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(ErrorCode error, String message, Map<String, String> fields) {

	public ErrorResponse(ErrorCode error, String message) {
		this(error, message, null);
	}
}
