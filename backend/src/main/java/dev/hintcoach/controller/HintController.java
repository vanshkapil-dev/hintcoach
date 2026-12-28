package dev.hintcoach.controller;

import dev.hintcoach.dto.HintRequest;
import dev.hintcoach.dto.HintResponse;
import dev.hintcoach.security.JwtService;
import dev.hintcoach.service.HintService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Hints")
@RestController
@RequestMapping("/api/hints")
public class HintController {

	private final HintService hintService;

	public HintController(HintService hintService) {
		this.hintService = hintService;
	}

	@Operation(summary = "Get one hint (level 1, 2 or 3)",
			description = "Opening a new level uses 1 of the 10 daily hints. Opening the same level again is free. "
					+ "Errors: 409 HINT_LOCKED, 429 DAILY_LIMIT_REACHED, 502 AI_INVALID_RESPONSE, "
					+ "503 AI_UNAVAILABLE or AI_NOT_CONFIGURED.")
	@PostMapping
	public HintResponse requestHint(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody HintRequest request) {
		return hintService.requestHint(JwtService.userId(jwt), request);
	}
}
