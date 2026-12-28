package dev.hintcoach.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import dev.hintcoach.config.LimitProperties;
import dev.hintcoach.dto.QuotaResponse;
import dev.hintcoach.entity.UsageTracking;
import dev.hintcoach.exception.ApiException;
import dev.hintcoach.exception.ErrorCode;
import dev.hintcoach.repository.UsageTrackingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Daily limits. A caller first reserves a slot and then does the work. If the work fails, it refunds the
 * slot. Reserving returns the UTC day, so a refund after midnight still goes to the right day.
 */
@Service
public class UsageService {

	private final UsageTrackingRepository usageRepository;
	private final LimitProperties limits;
	private final Clock clock;

	public UsageService(UsageTrackingRepository usageRepository, LimitProperties limits, Clock clock) {
		this.usageRepository = usageRepository;
		this.limits = limits;
		this.clock = clock;
	}

	@Transactional
	public LocalDate reserveHint(Long userId) {
		LocalDate day = today();
		if (usageRepository.reserveHint(userId, day, limits.hintsPerDay()) == 0) {
			throw new ApiException(ErrorCode.DAILY_LIMIT_REACHED,
					"You used all " + limits.hintsPerDay() + " hints for today. They reset at 00:00 UTC.");
		}
		return day;
	}

	@Transactional
	public void refundHint(Long userId, LocalDate day) {
		usageRepository.refundHint(userId, day);
	}

	@Transactional
	public LocalDate reserveCodeCheck(Long userId) {
		LocalDate day = today();
		if (usageRepository.reserveCodeCheck(userId, day, limits.codeChecksPerDay()) == 0) {
			throw new ApiException(ErrorCode.DAILY_LIMIT_REACHED,
					"You used all " + limits.codeChecksPerDay() + " code checks for today. They reset at 00:00 UTC.");
		}
		return day;
	}

	@Transactional
	public void refundCodeCheck(Long userId, LocalDate day) {
		usageRepository.refundCodeCheck(userId, day);
	}

	@Transactional(readOnly = true)
	public QuotaResponse quota(Long userId) {
		LocalDate day = today();
		Optional<UsageTracking> usage = usageRepository.findByUserIdAndUsageDate(userId, day);
		int hintsUsed = usage.map(UsageTracking::getHintsUsed).orElse(0);
		int codeChecksUsed = usage.map(UsageTracking::getCodeChecksUsed).orElse(0);
		return new QuotaResponse(
				Math.max(0, limits.hintsPerDay() - hintsUsed), limits.hintsPerDay(),
				Math.max(0, limits.codeChecksPerDay() - codeChecksUsed), limits.codeChecksPerDay(),
				day.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
	}

	private LocalDate today() {
		return LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
	}
}
