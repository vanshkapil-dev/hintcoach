package dev.hintcoach.security;

import java.io.IOException;

import dev.hintcoach.exception.ApiException;
import dev.hintcoach.exception.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

/** Rejects request bodies that are too big, before they are parsed into objects. */
public class RequestSizeFilter extends OncePerRequestFilter {

	private static final String MESSAGE = "The request is too large.";

	private final int maxBytes;
	private final ApiErrorWriter errorWriter;

	public RequestSizeFilter(int maxBytes, ApiErrorWriter errorWriter) {
		this.maxBytes = maxBytes;
		this.errorWriter = errorWriter;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (request.getContentLengthLong() > maxBytes) {
			errorWriter.write(response, ErrorCode.PAYLOAD_TOO_LARGE, MESSAGE);
			return;
		}
		// A "chunked" request does not announce its size, so we also count while the body is being read.
		chain.doFilter(new ContentCachingRequestWrapper(request, maxBytes) {
			@Override
			protected void handleContentOverflow(int limit) {
				throw new ApiException(ErrorCode.PAYLOAD_TOO_LARGE, MESSAGE);
			}
		}, response);
	}
}
