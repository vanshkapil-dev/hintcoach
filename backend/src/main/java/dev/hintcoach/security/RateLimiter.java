package dev.hintcoach.security;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;

/**
 * Counts requests per key in fixed one-minute windows. When a new minute starts, the whole map is
 * replaced, so old keys never pile up in memory. The counts live in this process only.
 */
@Component
public class RateLimiter {

	private record Window(long minute, ConcurrentMap<String, AtomicInteger> counts) {
	}

	private final Clock clock;
	private final AtomicReference<Window> current = new AtomicReference<>(new Window(0, new ConcurrentHashMap<>()));

	public RateLimiter(Clock clock) {
		this.clock = clock;
	}

	/** Returns false when this key has already used its limit in the current minute. */
	public boolean tryAcquire(String key, int limitPerMinute) {
		long minute = clock.millis() / 60_000;
		Window window = current.updateAndGet(
				old -> old.minute() == minute ? old : new Window(minute, new ConcurrentHashMap<>()));
		return window.counts().computeIfAbsent(key, k -> new AtomicInteger()).incrementAndGet() <= limitPerMinute;
	}
}
