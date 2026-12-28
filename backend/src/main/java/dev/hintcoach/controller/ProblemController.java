package dev.hintcoach.controller;

import dev.hintcoach.dto.ProblemRequest;
import dev.hintcoach.dto.ProblemResponse;
import dev.hintcoach.security.JwtService;
import dev.hintcoach.service.ProblemService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Problems")
@RestController
@RequestMapping("/api/problems")
public class ProblemController {

	private final ProblemService problemService;

	public ProblemController(ProblemService problemService) {
		this.problemService = problemService;
	}

	@Operation(summary = "Register the problem on screen and get the hints you already opened",
			description = "Free: uses no quota. The problem text is only fingerprinted, never stored. "
					+ "Errors: 400 VALIDATION_FAILED.")
	@PostMapping
	public ProblemResponse open(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProblemRequest request) {
		return problemService.open(JwtService.userId(jwt), request);
	}
}
