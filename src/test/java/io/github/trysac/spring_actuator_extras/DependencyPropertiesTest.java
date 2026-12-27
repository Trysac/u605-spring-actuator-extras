package io.github.trysac.spring_actuator_extras;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class DependencyPropertiesTest {
  private static DependencyProperties bind(Map<String, Object> values) {
    StandardEnvironment environment = new StandardEnvironment();
    environment.getPropertySources().addFirst(new MapPropertySource("test", values));
    return DependencyProperties.from(environment);
  }

  @Test
  void onlyTheUrlIsNeeded() {
    DependencyProperties properties =
        bind(Map.of("extras.dependencies.billing.url", "http://localhost:8080/ping"));
    assertThat(properties.cache()).isEqualTo(Duration.ofSeconds(10));
    assertThat(properties.dependencies())
        .containsExactly(
            Map.entry(
                "billing",
                new DependencyProperties.Dependency(
                    URI.create("http://localhost:8080/ping"), Duration.ofSeconds(1), true)));
  }

  @Test
  void everyValueCanBeSet() {
    DependencyProperties properties =
        bind(
            Map.of(
                "extras.dependencies.cache", "30s",
                "extras.dependencies.billing.url", "https://host/a?token=1",
                "extras.dependencies.billing.timeout", "250ms",
                "extras.dependencies.billing.required", "false"));
    DependencyProperties.Dependency billing = properties.dependencies().get("billing");
    assertThat(properties.cache()).isEqualTo(Duration.ofSeconds(30));
    assertThat(billing.timeout()).isEqualTo(Duration.ofMillis(250));
    assertThat(billing.required()).isFalse();
    assertThat(billing.displayUrl()).isEqualTo("https://host/a");
  }

  @Test
  void aDependencyWithoutUrlIsRefused() {
    assertThatThrownBy(() -> bind(Map.of("extras.dependencies.billing.timeout", "1s")))
        .hasStackTraceContaining("billing");
  }

  @Test
  void timesMustMakeSense() {
    URI url = URI.create("http://host/");
    assertThatThrownBy(() -> new DependencyProperties.Dependency(url, Duration.ZERO, true))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("timeout must be positive");
    assertThatThrownBy(() -> new DependencyProperties(Duration.ofSeconds(-1), Map.of()))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
