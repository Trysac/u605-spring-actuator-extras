package io.github.trysac.spring_actuator_extras;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.autoconfigure.actuate.endpoint.HealthEndpointAutoConfiguration;
import org.springframework.boot.health.autoconfigure.registry.HealthContributorRegistryAutoConfiguration;
import org.springframework.boot.health.contributor.CompositeHealthContributor;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Sends real requests to a server on this computer. */
class DependencyHealthIndicatorTest {
  private static final String URL = "extras.dependencies.billing.url=http://localhost:PORT/ping";

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  HealthContributorRegistryAutoConfiguration.class,
                  HealthEndpointAutoConfiguration.class,
                  ExtraActuatorAutoConfiguration.class));

  private static String urlOf(LocalServer server) {
    return URL.replace("PORT", Integer.toString(server.port()));
  }

  private static Health billing(CompositeHealthContributor dependencies) {
    return ((HealthIndicator) dependencies.getContributor("billing")).health();
  }

  private static DependencyHealthIndicator indicator(String url, Duration cache, Clock clock) {
    return new DependencyHealthIndicator(
        new DependencyProperties.Dependency(URI.create(url), Duration.ofSeconds(5), true),
        cache,
        clock,
        new DefaultDependencyHttpClient());
  }

  @Test
  void anAnswer200IsUp() throws IOException {
    try (LocalServer server = LocalServer.answering(200)) {
      runner
          .withPropertyValues(urlOf(server))
          .run(
              context -> {
                Health health = billing(context.getBean(CompositeHealthContributor.class));
                assertThat(health.getStatus()).isEqualTo(Status.UP);
                assertThat(health.getDetails())
                    .containsEntry("status", 200)
                    .containsEntry("url", server.url());
                assertThat(context.getBean(HealthEndpoint.class).health().getStatus())
                    .isEqualTo(Status.UP);
                assertThat(
                        context
                            .getBean(HealthEndpoint.class)
                            .healthForPath("dependencies", "billing")
                            .getStatus())
                    .isEqualTo(Status.UP);
              });
    }
  }

  @Test
  void anAnswer503IsDown() throws IOException {
    try (LocalServer server = LocalServer.answering(503)) {
      runner
          .withPropertyValues(urlOf(server))
          .run(
              context -> {
                Health health = billing(context.getBean(CompositeHealthContributor.class));
                assertThat(health.getStatus()).isEqualTo(Status.DOWN);
                assertThat(health.getDetails()).containsEntry("status", 503);
                assertThat(context.getBean(HealthEndpoint.class).health().getStatus())
                    .isEqualTo(Status.DOWN);
              });
    }
  }

  @Test
  void aServerThatDoesNotAnswerInTimeIsDown() throws IOException {
    try (LocalServer server = LocalServer.silent()) {
      runner
          .withPropertyValues(urlOf(server), "extras.dependencies.billing.timeout=100ms")
          .run(
              context -> {
                Health health = billing(context.getBean(CompositeHealthContributor.class));
                assertThat(health.getStatus()).isEqualTo(Status.DOWN);
                assertThat(health.getDetails()).containsEntry("error", "timeout");
              });
    }
  }

  @Test
  void aClosedPortIsDown() throws IOException {
    LocalServer server = LocalServer.answering(200);
    server.close();
    Health health = indicator(server.url(), Duration.ZERO, Clock.systemUTC()).health();
    assertThat(health.getStatus()).isEqualTo(Status.DOWN);
    assertThat(health.getDetails()).containsEntry("error", "connection failed");
  }

  @Test
  void anOptionalDependencyThatFailsIsDegraded() throws IOException {
    try (LocalServer server = LocalServer.answering(503)) {
      runner
          .withPropertyValues(urlOf(server), "extras.dependencies.billing.required=false")
          .run(
              context -> {
                Health health = billing(context.getBean(CompositeHealthContributor.class));
                assertThat(health.getDetails())
                    .containsEntry("degraded", true)
                    .containsEntry("status", 503);
                assertThat(context.getBean(HealthEndpoint.class).health().getStatus())
                    .isEqualTo(Status.UP);
              });
    }
  }

  @Test
  void anOptionalDependencyThatWorksIsNotDegraded() throws IOException {
    try (LocalServer server = LocalServer.answering(200)) {
      runner
          .withPropertyValues(urlOf(server), "extras.dependencies.billing.required=false")
          .run(
              context ->
                  assertThat(
                          billing(context.getBean(CompositeHealthContributor.class)).getDetails())
                      .doesNotContainKey("degraded"));
    }
  }

  /** The same time as {@code extras.dependencies.cache=10s}. */
  @Test
  void twoChecksWithinTheCacheTimeSendOneRequest() throws IOException {
    TestClock clock = new TestClock();
    try (LocalServer server = LocalServer.answering(200)) {
      DependencyHealthIndicator indicator = indicator(server.url(), Duration.ofSeconds(10), clock);
      indicator.health();
      clock.advance(Duration.ofMillis(9_999));
      indicator.health();
      assertThat(server.authorizations()).hasSize(1);
      clock.advance(Duration.ofMillis(1));
      indicator.health();
      assertThat(server.authorizations()).hasSize(2);
    }
  }

  @Test
  void theUserInformationIsSentButNeverShown() throws IOException {
    try (LocalServer server = LocalServer.answering(200)) {
      String url = server.url().replace("http://", "http://user:pass@");
      Health health = indicator(url, Duration.ZERO, Clock.systemUTC()).health();
      assertThat(health.getStatus()).isEqualTo(Status.UP);
      assertThat(health.getDetails()).containsEntry("url", server.url());
      assertThat(health.toString()).doesNotContain("user").doesNotContain("pass");
      assertThat(server.authorizations()).containsExactly("Basic dXNlcjpwYXNz");
    }
  }

  @Test
  void theDisplayUrlHasNoUserInformation() {
    DependencyProperties.Dependency dependency =
        new DependencyProperties.Dependency(
            URI.create("http://user:pass@host/"), Duration.ofSeconds(1), true);
    assertThat(dependency.displayUrl()).isEqualTo("http://host/");
    assertThat(dependency.toString()).contains("http://host/").doesNotContain("pass");
  }

  @Test
  void anInterruptedCheckIsNotCached() throws IOException {
    try (LocalServer server = LocalServer.answering(200)) {
      DependencyHealthIndicator indicator =
          indicator(server.url(), Duration.ofSeconds(10), new TestClock());
      Thread.currentThread().interrupt();
      Health interrupted = indicator.health();
      assertThat(Thread.interrupted()).isTrue();
      assertThat(interrupted.getDetails()).containsEntry("error", "interrupted");
      assertThat(indicator.health().getStatus()).isEqualTo(Status.UP);
    }
  }

  private static final class TestClock extends Clock {
    private Instant now = Instant.parse("2026-01-01T00:00:00Z");

    void advance(Duration time) {
      now = now.plus(time);
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }
}
