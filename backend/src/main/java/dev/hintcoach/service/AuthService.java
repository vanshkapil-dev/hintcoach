package dev.hintcoach.service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Locale;
import java.util.Optional;

import dev.hintcoach.dto.AuthResponse;
import dev.hintcoach.dto.LoginRequest;
import dev.hintcoach.dto.RegisterRequest;
import dev.hintcoach.dto.UserResponse;
import dev.hintcoach.entity.User;
import dev.hintcoach.exception.ApiException;
import dev.hintcoach.exception.ErrorCode;
import dev.hintcoach.repository.UserRepository;
import dev.hintcoach.security.JwtService;
import dev.hintcoach.security.RateLimiter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

	private static final int LOGIN_ATTEMPTS_PER_MINUTE = 10;
	/** BCrypt ignores everything after 72 bytes, so we refuse longer passwords. */
	private static final int BCRYPT_MAX_BYTES = 72;

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final RateLimiter rateLimiter;
	private final Clock clock;
	private final String dummyHash;

	public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
			RateLimiter rateLimiter, Clock clock) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.rateLimiter = rateLimiter;
		this.clock = clock;
		this.dummyHash = passwordEncoder.encode("not-a-real-password");
	}

	public AuthResponse register(RegisterRequest request) {
		if (request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "The password is too long.");
		}
		User user = new User(normalize(request.email()), passwordEncoder.encode(request.password()), clock.instant());
		try {
			// The UNIQUE constraint decides who wins if two requests register the same email together.
			return toResponse(userRepository.saveAndFlush(user));
		}
		catch (DataIntegrityViolationException ex) {
			throw new ApiException(ErrorCode.EMAIL_TAKEN, "An account with this email already exists.", ex);
		}
	}

	public AuthResponse login(LoginRequest request) {
		String email = normalize(request.email());
		if (!rateLimiter.tryAcquire("login:" + email, LOGIN_ATTEMPTS_PER_MINUTE)) {
			throw new ApiException(ErrorCode.TOO_MANY_REQUESTS, "Too many login attempts. Please wait a minute.");
		}
		Optional<User> user = userRepository.findByEmail(email);
		// Always do one BCrypt check. Otherwise a fast reply would reveal that the email is unknown.
		String hash = user.map(User::getPasswordHash).orElse(dummyHash);
		boolean matches = passwordEncoder.matches(request.password(), hash);
		if (user.isEmpty() || !matches) {
			throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Wrong email or password.");
		}
		return toResponse(user.get());
	}

	public UserResponse currentUser(Long userId) {
		return userRepository.findById(userId)
				.map(user -> new UserResponse(user.getEmail()))
				.orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED, "Please sign in to continue."));
	}

	/** The database deletes the user's progress, usage and code check history too (ON DELETE CASCADE). */
	public void deleteAccount(Long userId) {
		userRepository.deleteById(userId);
	}

	private AuthResponse toResponse(User user) {
		Jwt token = jwtService.createToken(user.getId());
		return new AuthResponse(token.getTokenValue(), token.getExpiresAt(), user.getEmail());
	}

	private static String normalize(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}
}
