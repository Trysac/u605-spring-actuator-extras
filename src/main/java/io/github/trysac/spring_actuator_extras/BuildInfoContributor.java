package io.github.trysac.spring_actuator_extras;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.io.support.PropertiesLoaderUtils;

/**
 * Adds the block {@code build} with the keys {@code version}, {@code commit} and {@code time}. They
 * come from {@code META-INF/build-info.properties} and {@code git.properties}. Keys without a value
 * are left out, and so is the whole block when nothing is known. Keys that another contributor
 * already put in the block, such as the ones of Spring Boot, are kept.
 */
public final class BuildInfoContributor implements InfoContributor {
  private final Map<String, Object> build;

  /** Reads the files from the class path of the application. */
  public BuildInfoContributor() {
    this(new DefaultResourceLoader());
  }

  /**
   * Reads the files through a resource loader.
   *
   * @param resources the loader that finds the two files on its class path
   */
  public BuildInfoContributor(ResourceLoader resources) {
    Properties info = load(resources.getResource("classpath:META-INF/build-info.properties"));
    Properties git = load(resources.getResource("classpath:git.properties"));
    Map<String, Object> values = new LinkedHashMap<>();
    putFirst(values, "version", info.getProperty("build.version"));
    putFirst(
        values,
        "commit",
        git.getProperty("git.commit.id"),
        git.getProperty("git.commit.id.full"),
        git.getProperty("git.commit.id.abbrev"));
    putFirst(values, "time", info.getProperty("build.time"), git.getProperty("git.commit.time"));
    this.build = values;
  }

  @Override
  public void contribute(Info.Builder builder) {
    if (!build.isEmpty()) {
      Map<Object, Object> merged = new LinkedHashMap<>();
      if (builder.build().getDetails().get("build") instanceof Map<?, ?> existing) {
        merged.putAll(existing);
      }
      merged.putAll(build);
      builder.withDetail("build", merged);
    }
  }

  private static void putFirst(Map<String, Object> values, String key, String... candidates) {
    for (String candidate : candidates) {
      if (candidate != null && !candidate.isBlank()) {
        values.put(key, candidate);
        return;
      }
    }
  }

  private static Properties load(Resource file) {
    if (!file.exists()) {
      return new Properties();
    }
    try {
      return PropertiesLoaderUtils.loadProperties(file);
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read " + file.getDescription(), e);
    }
  }
}
