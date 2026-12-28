package dev.hintcoach.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.List;

import dev.hintcoach.dto.HintDto;
import dev.hintcoach.dto.ProblemRequest;
import dev.hintcoach.dto.ProblemResponse;
import dev.hintcoach.entity.Problem;
import dev.hintcoach.repository.HintRepository;
import dev.hintcoach.repository.ProblemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProblemService {

	private static final int LAST_LEVEL = 3;

	private final ProblemRepository problemRepository;
	private final HintRepository hintRepository;
	private final ProgressService progressService;
	private final Clock clock;

	public ProblemService(ProblemRepository problemRepository, HintRepository hintRepository,
			ProgressService progressService, Clock clock) {
		this.problemRepository = problemRepository;
		this.hintRepository = hintRepository;
		this.progressService = progressService;
		this.clock = clock;
	}

	/** Registers the problem and returns the hints this user already opened. Costs no quota. */
	@Transactional
	public ProblemResponse open(Long userId, ProblemRequest request) {
		Problem problem = findOrCreate(request);
		int unlocked = progressService.hintsUnlocked(userId, problem.getId());
		List<HintDto> hints = hintRepository.findByProblemIdOrderByLevel(problem.getId()).stream()
				.filter(hint -> hint.getLevel() <= unlocked)
				.map(hint -> new HintDto(hint.getLevel(), hint.getContent()))
				.toList();
		return new ProblemResponse(problem.getSlug(), problem.getTitle(), problem.getDifficulty(),
				visiblePattern(problem, unlocked), hints);
	}

	@Transactional
	public Problem findOrCreate(ProblemRequest request) {
		String hash = fingerprint(request);
		return problemRepository.findBySlugAndContentHash(request.slug(), hash).orElseGet(() -> {
			problemRepository.insertIfAbsent(request.slug(), hash, request.title(), request.difficulty().name(),
					clock.instant());
			return problemRepository.findBySlugAndContentHash(request.slug(), hash).orElseThrow();
		});
	}

	/** The pattern is part of Hint 3, so nobody sees it earlier. */
	static String visiblePattern(Problem problem, int unlockedLevel) {
		boolean visible = unlockedLevel >= LAST_LEVEL && problem.getPattern() != null;
		return visible ? problem.getPattern().getLabel() : null;
	}

	/**
	 * SHA-256 of the problem text. The text comes from the browser, so a user could send a fake text for
	 * a real slug. Because the hash is part of the cache key, a fake text gets its own hints and can
	 * never replace the hints that other users see.
	 */
	static String fingerprint(ProblemRequest request) {
		String text = String.join("\n",
				normalize(request.title()),
				request.difficulty().name(),
				normalize(request.description()),
				normalize(request.constraints()),
				normalize(request.examples()));
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(hash);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("Every Java runtime must support SHA-256", ex);
		}
	}

	private static String normalize(String text) {
		return text == null ? "" : text.strip().replaceAll("\\s+", " ");
	}
}
