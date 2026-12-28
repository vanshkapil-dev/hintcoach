package dev.hintcoach.controller;

import dev.hintcoach.dto.ProgressResponse;
import dev.hintcoach.dto.QuotaResponse;
import dev.hintcoach.security.JwtService;
import dev.hintcoach.service.ProgressService;
import dev.hintcoach.service.UsageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Progress and usage")
@RestController
@RequestMapping("/api")
public class ProgressController {

	private final ProgressService progressService;
	private final UsageService usageService;

	public ProgressController(ProgressService progressService, UsageService usageService) {
		this.progressService = progressService;
		this.usageService = usageService;
	}

	@Operation(summary = "Get your statistics",
			description = "The pattern of a problem you are solving today is left out until you open its Hint 3.")
	@GetMapping("/progress")
	public ProgressResponse progress(@AuthenticationPrincipal Jwt jwt) {
		return progressService.getProgress(JwtService.userId(jwt));
	}

	@Operation(summary = "Get today's remaining hints and code checks")
	@GetMapping("/usage")
	public QuotaResponse usage(@AuthenticationPrincipal Jwt jwt) {
		return usageService.quota(JwtService.userId(jwt));
	}
}
