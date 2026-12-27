package io.github.trysac.spring_actuator_extras;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.actuate.info.Info;
import org.springframework.core.io.DefaultResourceLoader;

class BuildInfoContributorTest {
  private static final String BUILD_INFO = "META-INF/build-info.properties";
  private static final String GIT = "git.properties";

  @TempDir private Path classes;

  private void write(String name, String text) throws IOException {
    Path file = classes.resolve(name);
    Files.createDirectories(file.getParent());
    Files.writeString(file, text);
  }

  private Map<String, Object> details() throws IOException {
    try (URLClassLoader loader = new URLClassLoader(new URL[] {classes.toUri().toURL()}, null)) {
      Info.Builder builder = new Info.Builder();
      new BuildInfoContributor(new DefaultResourceLoader(loader)).contribute(builder);
      return builder.build().getDetails();
    }
  }

  @Test
  void bothFilesGiveTheThreeKeys() throws IOException {
    write(BUILD_INFO, "build.version=1.2.3\nbuild.time=2026-01-02T03:04:05Z\n");
    write(GIT, "git.commit.id=abc123\ngit.commit.time=2025-01-01T00:00:00Z\n");
    assertThat(details())
        .containsExactly(
            Map.entry(
                "build",
                Map.of("version", "1.2.3", "commit", "abc123", "time", "2026-01-02T03:04:05Z")));
  }

  @Test
  void withoutGitTheCommitIsLeftOut() throws IOException {
    write(BUILD_INFO, "build.version=1.2.3\n");
    assertThat(details()).containsExactly(Map.entry("build", Map.of("version", "1.2.3")));
  }

  @Test
  void withoutBuildInfoTheVersionIsLeftOut() throws IOException {
    write(GIT, "git.commit.id.abbrev=abc\ngit.commit.time=2025-01-01T00:00:00Z\n");
    assertThat(details())
        .containsExactly(
            Map.entry("build", Map.of("commit", "abc", "time", "2025-01-01T00:00:00Z")));
  }

  @Test
  void withoutFilesThereIsNoBlock() throws IOException {
    assertThat(details()).isEmpty();
  }

  @Test
  void keysOfAnotherContributorAreKept() {
    Info.Builder builder = new Info.Builder();
    builder.withDetail("build", Map.of("artifact", "shop", "version", "old"));
    new BuildInfoContributor().contribute(builder);
    assertThat(builder.build().getDetails().get("build"))
        .isEqualTo(
            Map.of(
                "artifact", "shop",
                "version", "1.0.0",
                "commit", "abcdef1234567890",
                "time", "2023-01-01T00:00:00Z"));
  }
}
