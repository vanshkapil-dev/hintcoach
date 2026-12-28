package dev.hintcoach.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import dev.hintcoach.entity.UsageTracking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;

/**
 * The reserve queries check the limit and add 1 in a single SQL statement. PostgreSQL locks the row
 * while it does that, so parallel requests can never go over the limit. They return 1 when a slot was
 * reserved and 0 when the limit is reached.
 */
public interface UsageTrackingRepository extends JpaRepository<UsageTracking, Long> {

	Optional<UsageTracking> findByUserIdAndUsageDate(Long userId, LocalDate usageDate);

	List<UsageTracking> findByUserIdAndUsageDateGreaterThanEqual(Long userId, LocalDate from);

	@Modifying
	@NativeQuery("""
			INSERT INTO usage_tracking (user_id, usage_date, hints_used, code_checks_used)
			VALUES (:userId, :day, 1, 0)
			ON CONFLICT (user_id, usage_date) DO UPDATE SET hints_used = usage_tracking.hints_used + 1
			WHERE usage_tracking.hints_used < :dailyLimit
			""")
	int reserveHint(Long userId, LocalDate day, int dailyLimit);

	@Modifying
	@NativeQuery("""
			INSERT INTO usage_tracking (user_id, usage_date, hints_used, code_checks_used)
			VALUES (:userId, :day, 0, 1)
			ON CONFLICT (user_id, usage_date) DO UPDATE SET code_checks_used = usage_tracking.code_checks_used + 1
			WHERE usage_tracking.code_checks_used < :dailyLimit
			""")
	int reserveCodeCheck(Long userId, LocalDate day, int dailyLimit);

	@Modifying
	@Query("""
			update UsageTracking u set u.hintsUsed = u.hintsUsed - 1
			where u.userId = :userId and u.usageDate = :day and u.hintsUsed > 0
			""")
	void refundHint(Long userId, LocalDate day);

	@Modifying
	@Query("""
			update UsageTracking u set u.codeChecksUsed = u.codeChecksUsed - 1
			where u.userId = :userId and u.usageDate = :day and u.codeChecksUsed > 0
			""")
	void refundCodeCheck(Long userId, LocalDate day);
}
