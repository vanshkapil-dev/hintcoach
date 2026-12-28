package dev.hintcoach.security;

import java.time.Clock;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RateLimiterTest {

	private final Clock clock = mock(Clock.class);
	private final RateLimiter rateLimiter = new RateLimiter(clock);

	@Test
	void blocksAfterTheLimitAndResetsInTheNextMinute() {
		when(clock.millis()).thenReturn(60_000L);
		assertThat(rateLimiter.tryAcquire("a", 2)).isTrue();
		assertThat(rateLimiter.tryAcquire("a", 2)).isTrue();
		assertThat(rateLimiter.tryAcquire("a", 2)).isFalse();
		assertThat(rateLimiter.tryAcquire("b", 2)).as("other keys are not affected").isTrue();

		when(clock.millis()).thenReturn(120_000L);
		assertThat(rateLimiter.tryAcquire("a", 2)).isTrue();
	}
}
