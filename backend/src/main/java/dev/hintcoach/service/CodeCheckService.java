package dev.hintcoach.service;

import java.time.LocalDate;

import dev.hintcoach.dto.CodeCheckRequest;
import dev.hintcoach.dto.CodeCheckResponse;
import dev.hintcoach.entity.Problem;
import dev.hintcoach.integration.CodeAnalysis;
import dev.hintcoach.integration.GeminiClient;
import org.springframework.stereotype.Service;

/** The submitted code exists only in memory during this request. It is never saved and never logged. */
@Service
public class CodeCheckService {

	private final ProblemService problemService;
	private final ProgressService progressService;
	private final UsageService usageService;
	private final GeminiClient geminiClient;

	public CodeCheckService(ProblemService problemService, ProgressService progressService,
			UsageService usageService, GeminiClient geminiClient) {
		this.problemService = problemService;
		this.progressService = progressService;
		this.usageService = usageService;
		this.geminiClient = geminiClient;
	}

	public CodeCheckResponse check(Long userId, CodeCheckRequest request) {
		Problem problem = problemService.findOrCreate(request.problem());
		CodeAnalysis analysis = analyze(userId, problem, request);
		return new CodeCheckResponse(analysis.timeComplexity(), analysis.spaceComplexity(), analysis.bugs(),
				analysis.edgeCases(), analysis.suggestions(), usageService.quota(userId));
	}

	private CodeAnalysis analyze(Long userId, Problem problem, CodeCheckRequest request) {
		LocalDate day = usageService.reserveCodeCheck(userId);
		boolean completed = false;
		try {
			CodeAnalysis analysis = geminiClient.analyzeCode(request.problem(), request.language(), request.code());
			progressService.recordCodeCheck(userId, problem.getId(), request.language(), analysis);
			completed = true;
			return analysis;
		}
		finally {
			if (!completed) {
				usageService.refundCodeCheck(userId, day);
			}
		}
	}
}
