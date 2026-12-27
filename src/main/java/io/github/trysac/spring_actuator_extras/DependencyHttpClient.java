package io.github.trysac.spring_actuator_extras;

import java.net.URI;
import java.time.Duration;

/** Sends the request that decides whether a dependency is up. Define a bean to replace it. */
@FunctionalInterface
public interface DependencyHttpClient {

  /**
   * Requests a URL once.
   *
   * @param url the URL of the dependency
   * @param timeout the longest time to wait for the complete answer
   * @return the outcome; failures are reported here and never thrown
   */
  HealthResponse check(URI url, Duration timeout);
}
