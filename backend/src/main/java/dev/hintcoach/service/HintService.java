package dev.hintcoach.service;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Stream;

import dev.hintcoach.dto.HintRequest;
import dev.hintcoach.dto.HintResponse;
import dev.hintcoach.dto.ProblemRequest;
import dev.hintcoach.entity.Hint;
import dev.hintcoach.entity.Problem;
import dev.hintcoach.exception.ApiException;
import dev.hintcoach.exception.ErrorCode;
import dev.hintcoach.integration.AiAnswer;
import dev.hintcoach.integration.GeminiClient;
import dev.hintcoach.integration.GeneratedHints;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The main flow of the app. It is not @Transactional on purpose: an AI call can take many seconds, and
 * a transaction would keep a database connection busy all that time. The services it calls use short
 * transactions of their own.
 */
@Service
public class HintService {

	private static final Logger log = LoggerFactory.getLogger(HintService.class);

	private static final int LOCK_COUNT = 64;
	private static final int LOCK_WAIT_SECONDS = 45;

	private final ProblemService problemService;
	private final ProgressService progressService;
	private final UsageService usageService;
	private final HintCacheService hintCache;
	private final GeminiClient geminiClient;

	/** A fixed set of locks. A problem always maps to the same lock. */
	private final List<Lock> locks = Stream.<Lock>generate(ReentrantLock::new).limit(LOCK_COUNT).toList();

	public HintService(ProblemService problemService, ProgressService progressService, UsageService usageService,
			HintCacheService hintCache, GeminiClient geminiClient) {
		this.problemService = problemService;
		this.progressService = progressService;
		this.usageService = usageService;
		this.hintCache = hintCache;
		this.geminiClient = geminiClient;
	}

	public HintResponse requestHint(Long userId, HintRequest request) {
		Problem problem = problemService.findOrCreate(request.problem());
		int level = request.level();
		int unlocked = progressService.hintsUnlocked(userId, problem.getId());

		if (level > unlocked + 1) {
			throw new ApiException(ErrorCode.HINT_LOCKED, "Open hint " + (unlocked + 1) + " first.");
		}

		boolean alreadyUnlocked = level <= unlocked;
		List<Hint> hints = alreadyUnlocked
				? getOrGenerate(problem, request.problem())
				: unlockNextHint(userId, problem, request);

		return new HintResponse(level, hints.get(level - 1).getContent(),
				ProblemService.visiblePattern(problem, level), usageService.quota(userId));
	}

	/** Reserve one slot, get the hint, then keep the slot or give it back. */
	private List<Hint> unlockNextHint(Long userId, Problem problem, HintRequest request) {
		LocalDate day = usageService.reserveHint(userId);
		boolean unlockedNow = false;
		try {
			List<Hint> hints = getOrGenerate(problem, request.problem());
			// False if a double click already unlocked this level. Then this request must be free.
			unlockedNow = progressService.unlockHint(userId, problem.getId(), request.level());
			return hints;
		}
		finally {
			if (!unlockedNow) {
				usageService.refundHint(userId, day);
			}
		}
	}

	/** Cache first. On a miss, only one request per problem calls the AI; the others wait for its result. */
	private List<Hint> getOrGenerate(Problem problem, ProblemRequest statement) {
		List<Hint> cached = hintCache.find(problem.getId());
		if (!cached.isEmpty()) {
			log.info("Hint cache HIT: problem={}", problem.getSlug());
			return cached;
		}

		Lock lock = locks.get(Math.floorMod(problem.getId(), LOCK_COUNT));
		acquire(lock);
		try {
			cached = hintCache.find(problem.getId());
			if (!cached.isEmpty()) {
				log.info("Hint cache HIT after waiting: problem={}", problem.getSlug());
				return cached;
			}
			log.info("Hint cache MISS: problem={}", problem.getSlug());
			AiAnswer<GeneratedHints> answer = geminiClient.generateHints(statement);
			return hintCache.save(problem.getId(), answer.value(), answer.model());
		}
		finally {
			lock.unlock();
		}
	}

	private static void acquire(Lock lock) {
		try {
			if (lock.tryLock(LOCK_WAIT_SECONDS, TimeUnit.SECONDS)) {
				return;
			}
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
		throw new ApiException(ErrorCode.AI_UNAVAILABLE, "The AI service is busy. Please try again in a moment.");
	}
}
