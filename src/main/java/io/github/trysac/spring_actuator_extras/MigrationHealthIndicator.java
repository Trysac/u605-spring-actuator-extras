package io.github.trysac.spring_actuator_extras;

import java.util.Objects;
import org.flywaydb.core.Flyway;
import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;

/** Reports {@code OUT_OF_SERVICE} while Flyway has migrations that are not applied. */
public final class MigrationHealthIndicator extends AbstractHealthIndicator {
  private final Flyway flyway;

  /**
   * Creates the indicator.
   *
   * @param flyway the Flyway instance whose migrations are counted
   */
  public MigrationHealthIndicator(Flyway flyway) {
    super("The pending migrations could not be read");
    this.flyway = Objects.requireNonNull(flyway);
  }

  @Override
  protected void doHealthCheck(Health.Builder builder) {
    int pending = flyway.info().pending().length;
    (pending == 0 ? builder.up() : builder.outOfService()).withDetail("pending", pending);
  }
}
