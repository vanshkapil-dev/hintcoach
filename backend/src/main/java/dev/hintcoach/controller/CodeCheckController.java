package dev.hintcoach.controller;

import dev.hintcoach.dto.CodeCheckRequest;
import dev.hintcoach.dto.CodeCheckResponse;
import dev.hintcoach.security.JwtService;
import dev.hintcoach.service.CodeCheckService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Code check")
@RestController
@RequestMapping("/api/code-checks")
public class CodeCheckController {

	private final CodeCheckService codeCheckService;

	public CodeCheckController(CodeCheckService codeCheckService) {
		this.codeCheckService = codeCheckService;
	}

	@Operation(summary = "Analyze code: complexity, bugs and edge cases, but never a fix",
			description = "Uses 1 of the 3 daily code checks. The code is never stored. "
					+ "Errors: 400 VALIDATION_FAILED, 429 DAILY_LIMIT_REACHED, 502 AI_INVALID_RESPONSE, "
					+ "503 AI_UNAVAILABLE or AI_NOT_CONFIGURED.")
	@PostMapping
	public CodeCheckResponse check(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CodeCheckRequest request) {
		return codeCheckService.check(JwtService.userId(jwt), request);
	}
}
