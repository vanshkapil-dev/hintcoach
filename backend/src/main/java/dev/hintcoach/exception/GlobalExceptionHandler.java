package dev.hintcoach.exception;

import java.util.Map;
import java.util.TreeMap;

import dev.hintcoach.dto.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every exception into an {@link ErrorResponse}. The parent class already handles Spring's own
 * exceptions (wrong method, wrong content type, unknown URL); we only change the body format.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ErrorResponse> handleApiException(ApiException ex) {
		return ResponseEntity.status(ex.getCode().getStatus())
				.body(new ErrorResponse(ex.getCode(), ex.getMessage()));
	}

	/** Anything unexpected: full details go to the log, the client gets a generic message. */
	@ExceptionHandler(Exception.class)
	ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
		log.error("Unexpected error", ex);
		return ResponseEntity.internalServerError()
				.body(new ErrorResponse(ErrorCode.INTERNAL_ERROR, "Something went wrong. Please try again."));
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		Map<String, String> fields = new TreeMap<>();
		for (FieldError error : ex.getFieldErrors()) {
			fields.putIfAbsent(error.getField(), error.getDefaultMessage());
		}
		return ResponseEntity.badRequest()
				.body(new ErrorResponse(ErrorCode.VALIDATION_FAILED, "Some fields are not valid.", fields));
	}

	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		// RequestSizeFilter can stop the request while Jackson is reading it. Jackson wraps that error.
		if (ex.getMostSpecificCause() instanceof ApiException cause) {
			return ResponseEntity.status(cause.getCode().getStatus())
					.body(new ErrorResponse(cause.getCode(), cause.getMessage()));
		}
		return ResponseEntity.badRequest().body(new ErrorResponse(ErrorCode.MALFORMED_REQUEST,
				"The request body is not valid JSON or has an unsupported value."));
	}

	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		ErrorCode code = ErrorCode.MALFORMED_REQUEST;
		if (status.value() == 404) {
			code = ErrorCode.NOT_FOUND;
		}
		else if (status.is5xxServerError()) {
			log.error("Unexpected error", ex);
			code = ErrorCode.INTERNAL_ERROR;
		}
		return ResponseEntity.status(status).headers(headers)
				.body(new ErrorResponse(code, "The request could not be processed."));
	}
}
