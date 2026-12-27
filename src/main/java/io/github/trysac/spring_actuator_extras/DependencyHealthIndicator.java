package io.github.trysac.spring_actuator_extras;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;

/**
 * Health of one HTTP dependency. A result is reused for the cache time, and simultaneous checks
 * share one request.
 *
 * <p>A failing optional dependency stays {@code UP} and carries the detail {@code degraded}, so it
 * is visible without making the application unhealthy.
 */
public final class DependencyHealthIndicator implements HealthIndicator {
  private final DependencyProperties.Dependency dependency;
  private final Duration cache;
  private final Clock clock;
  private final DependencyHttpClient client;
  private final ReentrantLock lock = new ReentrantLock();
  private Health last = Health.unknown().build();
  private Instant expires = Instant.MIN;

  /**
   * Creates the indicator.
   *
   * @param dependency the dependency to check
   * @param cache how long a result is reused; zero checks every time
   * @param clock the clock that measures the cache time
   * @param client the client that sends the request
   */
  public DependencyHealthIndicator(
      DependencyProperties.Dependency dependency,
      Duration cache,
      Clock clock,
      DependencyHttpClient client) {
    this.dependency = Objects.requireNonNull(dependency);
    this.cache = Objects.requireNonNull(cache);
    this.clock = Objects.requireNonNull(clock);
    this.client = Objects.requireNonNull(client);
  }

  @Override
  public Health health() {
    lock.lock();
    try {
      if (!clock.instant().isBefore(expires)) {
        last = toHealth(client.check(dependency.url(), dependency.timeout()));
        // An interrupted check says nothing about the dependency, so it is not reused.
        expires =
            Thread.currentThread().isInterrupted() ? Instant.MIN : clock.instant().plus(cache);
      }
      return last;
    } finally {
      lock.unlock();
    }
  }

  private Health toHealth(HealthResponse response) {
    boolean degraded = !response.isUp() && !dependency.required();
    Health.Builder health = response.isUp() || degraded ? Health.up() : Health.down();
    health.withDetail("url", dependency.displayUrl());
    response.status().ifPresent(status -> health.withDetail("status", status));
    response.error().ifPresent(error -> health.withDetail("error", error));
    if (degraded) {
      health.withDetail("degraded", true);
    }
    return health.build();
  }
}
