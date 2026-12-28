package dev.hintcoach.controller;

import dev.hintcoach.dto.AuthResponse;
import dev.hintcoach.dto.LoginRequest;
import dev.hintcoach.dto.RegisterRequest;
import dev.hintcoach.dto.UserResponse;
import dev.hintcoach.security.JwtService;
import dev.hintcoach.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Authentication")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@Operation(summary = "Create an account and get a token",
			description = "Errors: 400 VALIDATION_FAILED, 409 EMAIL_TAKEN, 429 TOO_MANY_REQUESTS.")
	@SecurityRequirements
	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
		return authService.register(request);
	}

	@Operation(summary = "Sign in and get a token",
			description = "Errors: 401 INVALID_CREDENTIALS, 429 TOO_MANY_REQUESTS.")
	@SecurityRequirements
	@PostMapping("/login")
	public AuthResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request);
	}

	@Operation(summary = "Get the signed-in user", description = "Errors: 401 UNAUTHORIZED.")
	@GetMapping("/me")
	public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
		return authService.currentUser(JwtService.userId(jwt));
	}

	@Operation(summary = "Delete the signed-in user and all of their data",
			description = "Cannot be undone. All tokens of this user stop working. Errors: 401 UNAUTHORIZED.")
	@DeleteMapping("/me")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteAccount(@AuthenticationPrincipal Jwt jwt) {
		authService.deleteAccount(JwtService.userId(jwt));
	}
}
