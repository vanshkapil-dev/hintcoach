package dev.hintcoach.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import dev.hintcoach.entity.Hint;
import dev.hintcoach.integration.GeneratedHints;
import dev.hintcoach.repository.HintRepository;
import dev.hintcoach.repository.ProblemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads and writes the hint cache in PostgreSQL. A problem has either no hints or all three. */
@Service
public class HintCacheService {

	private final HintRepository hintRepository;
	private final ProblemRepository problemRepository;
	private final Clock clock;

	public HintCacheService(HintRepository hintRepository, ProblemRepository problemRepository, Clock clock) {
		this.hintRepository = hintRepository;
		this.problemRepository = problemRepository;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<Hint> find(Long problemId) {
		return hintRepository.findByProblemIdOrderByLevel(problemId);
	}

	/** Saves all three levels in one transaction and returns what is really stored now. */
	@Transactional
	public List<Hint> save(Long problemId, GeneratedHints hints, String model) {
		Instant now = clock.instant();
		hintRepository.insertIfAbsent(problemId, 1, hints.level1().strip(), model, now);
		hintRepository.insertIfAbsent(problemId, 2, hints.level2().strip(), model, now);
		hintRepository.insertIfAbsent(problemId, 3, hints.level3().strip(), model, now);
		problemRepository.setPatternIfMissing(problemId, hints.pattern());
		return hintRepository.findByProblemIdOrderByLevel(problemId);
	}
}
