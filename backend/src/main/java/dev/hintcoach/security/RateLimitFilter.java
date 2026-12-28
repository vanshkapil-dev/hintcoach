package dev.hintcoach.security;

import java.io.IOException;

import dev.hintcoach.config.LimitProperties;
import dev.hintcoach.exception.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Stops one client from flooding the API. Signed-in requests are counted per user. Login and register
 * have no user yet, so they are counted per IP address, with a stricter limit.
 */
public class RateLimitFilter extends OncePerRequestFilter {

	private final RateLimiter rateLimiter;
	private final LimitProperties limits;
	private final ApiErrorWriter errorWriter;

	public RateLimitFilter(RateLimiter rateLimiter, LimitProperties limits, ApiErrorWriter errorWriter) {
		this.rateLimiter = rateLimiter;
		this.limits = limits;
		this.errorWriter = errorWriter;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !request.getRequestURI().startsWith("/api/");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		boolean allowed;
		if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
			allowed = rateLimiter.tryAcquire("user:" + token.getName(), limits.requestsPerMinute());
		}
		else {
			allowed = rateLimiter.tryAcquire("ip:" + request.getRemoteAddr(), limits.authRequestsPerMinute());
		}

		if (allowed) {
			chain.doFilter(request, response);
		}
		else {
			errorWriter.write(response, ErrorCode.TOO_MANY_REQUESTS, "Too many requests. Please wait a minute.");
		}
	}
}
