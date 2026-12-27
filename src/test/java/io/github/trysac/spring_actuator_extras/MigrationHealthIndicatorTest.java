package io.github.trysac.spring_actuator_extras;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

/** Runs the scripts of {@code db/migration} on H2 in memory. */
class MigrationHealthIndicatorTest {
  private static FluentConfiguration scripts(String name) {
    return Flyway.configure()
        .dataSource("jdbc:h2:mem:" + name + ";DB_CLOSE_DELAY=-1", "sa", "")
        .locations("classpath:db/migration/two");
  }

  @Test
  void afterTheMigrationNothingIsPending() {
    Flyway flyway = scripts("migrated").load();
    flyway.migrate();
    Health health = new MigrationHealthIndicator(flyway).health();
    assertThat(health.getStatus()).isEqualTo(Status.UP);
    assertThat(health.getDetails()).containsEntry("pending", 0);
  }

  @Test
  void aScriptThatIsNotAppliedIsPending() {
    scripts("behind").target("1").load().migrate();
    Health health = new MigrationHealthIndicator(scripts("behind").load()).health();
    assertThat(health.getStatus().getCode()).isEqualTo("OUT_OF_SERVICE");
    assertThat(health.getDetails()).containsEntry("pending", 1);
  }

  @Test
  void aDatabaseThatCannotBeOpenedIsDown() {
    Flyway flyway =
        Flyway.configure().dataSource("jdbc:h2:mem:absent;IFEXISTS=TRUE", "sa", "").load();
    assertThat(new MigrationHealthIndicator(flyway).health().getStatus()).isEqualTo(Status.DOWN);
  }
}
