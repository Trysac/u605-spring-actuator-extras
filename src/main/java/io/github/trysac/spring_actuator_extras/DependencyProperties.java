package io.github.trysac.spring_actuator_extras;

import java.net.URI;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.core.env.Environment;

/**
 * The properties under {@code extras.dependencies}. The key {@code cache} is the cache time, and
 * every other key that has properties of its own is the name of a dependency.
 *
 * @param cache how long a result is reused
 * @param dependencies the dependencies by name, in the order they are declared
 */
public record DependencyProperties(Duration cache, Map<String, Dependency> dependencies) {
  static final String PREFIX = "extras.dependencies";
  private static final Duration DEFAULT_CACHE = Duration.ofSeconds(10);

  /**
   * Checks and copies the values.
   *
   * @param cache how long a result is reused
   * @param dependencies the dependencies by name
   */
  public DependencyProperties {
    if (cache.isNegative()) {
      throw new IllegalArgumentException(PREFIX + ".cache must not be negative");
    }
    dependencies = Collections.unmodifiableMap(new LinkedHashMap<>(dependencies));
  }

  /**
   * Reads the properties from an environment.
   *
   * @param environment the environment of the application
   * @return the properties
   * @throws IllegalArgumentException if a dependency has no valid URL or a time is out of range
   */
  public static DependencyProperties from(Environment environment) {
    Binder binder = Binder.get(environment);
    Duration cache = binder.bind(PREFIX + ".cache", Duration.class).orElse(DEFAULT_CACHE);
    Map<String, Dependency> dependencies = new LinkedHashMap<>();
    binder
        .bind(PREFIX, Bindable.mapOf(String.class, Object.class))
        .orElse(Map.of())
        .forEach(
            (name, value) -> {
              if (value instanceof Map<?, ?> values) {
                dependencies.put(name, dependency(name, values));
              }
            });
    return new DependencyProperties(cache, dependencies);
  }

  private static Dependency dependency(String name, Map<?, ?> values) {
    Map<String, Object> source = new LinkedHashMap<>();
    values.forEach((key, value) -> source.put("dependency." + key, value));
    Raw raw =
        new Binder(new MapConfigurationPropertySource(source))
            .bindOrCreate("dependency", Bindable.of(Raw.class));
    try {
      return new Dependency(URI.create(raw.url()), raw.timeout(), raw.required());
    } catch (IllegalArgumentException e) {
      // The cause is left out on purpose: its message can contain the URL with its password.
      throw new IllegalArgumentException(
          PREFIX + "." + name + " needs an http or https url and a positive timeout");
    }
  }

  record Raw(
      @DefaultValue("") String url,
      @DefaultValue("1s") Duration timeout,
      @DefaultValue("true") boolean required) {}

  /**
   * One HTTP dependency.
   *
   * @param url the URL to request
   * @param timeout the longest time to wait for the answer
   * @param required whether a failure makes the application unhealthy
   */
  public record Dependency(URI url, Duration timeout, boolean required) {
    /**
     * Checks the values.
     *
     * @param url the URL to request
     * @param timeout the longest time to wait for the answer
     * @param required whether a failure makes the application unhealthy
     */
    public Dependency {
      String scheme = url.getScheme() == null ? "" : url.getScheme().toLowerCase(Locale.ROOT);
      if (!(scheme.equals("http") || scheme.equals("https")) || url.getHost() == null) {
        throw new IllegalArgumentException("url must be an http or https URL with a host");
      }
      if (timeout.isNegative() || timeout.isZero()) {
        throw new IllegalArgumentException("timeout must be positive");
      }
    }

    /**
     * Returns the URL without user information, query and fragment, which can hold secrets.
     *
     * @return the URL that is safe to show
     */
    public String displayUrl() {
      String port = url.getPort() < 0 ? "" : ":" + url.getPort();
      return url.getScheme() + "://" + url.getHost() + port + url.getRawPath();
    }

    /**
     * Describes the dependency without its secrets.
     *
     * @return the display URL, the timeout and whether it is required
     */
    @Override
    public String toString() {
      return "Dependency[url=%s, timeout=%s, required=%s]"
          .formatted(displayUrl(), timeout, required);
    }
  }
}
