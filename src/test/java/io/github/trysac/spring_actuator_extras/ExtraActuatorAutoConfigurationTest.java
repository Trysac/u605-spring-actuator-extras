package io.github.trysac.spring_actuator_extras;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.health.contributor.CompositeHealthContributor;
import org.springframework.boot.health.contributor.HealthContributor;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Checks with an {@code ApplicationContextRunner} that each contributor needs its property. */
class ExtraActuatorAutoConfigurationTest {
  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(ExtraActuatorAutoConfiguration.class));

  private static Flyway flyway() {
    return Flyway.configure().dataSource("jdbc:h2:mem:unused", "sa", "").load();
  }

  @Test
  void springBootFindsTheAutoConfiguration() {
    assertThat(
            ImportCandidates.load(
                org.springframework.boot.autoconfigure.AutoConfiguration.class,
                getClass().getClassLoader()))
        .contains(ExtraActuatorAutoConfiguration.class.getName());
  }

  @Test
  void withoutPropertiesNoContributorIsRegistered() {
    runner
        .withBean(Flyway.class, ExtraActuatorAutoConfigurationTest::flyway)
        .run(
            context ->
                assertThat(context)
                    .hasNotFailed()
                    .doesNotHaveBean(HealthContributor.class)
                    .doesNotHaveBean(InfoContributor.class)
                    .doesNotHaveBean(DependencyHttpClient.class));
  }

  @Test
  void aDependencyUrlRegistersOnlyTheDependencies() {
    runner
        .withPropertyValues("extras.dependencies.billing.url=http://localhost:1/ping")
        .run(
            context -> {
              assertThat(context).hasSingleBean(HealthContributor.class);
              assertThat(context).doesNotHaveBean(InfoContributor.class);
              assertThat(
                      context
                          .getBean(
                              "dependenciesHealthContributor", CompositeHealthContributor.class)
                          .getContributor("billing"))
                  .isInstanceOf(DependencyHealthIndicator.class);
            });
  }

  @Test
  void theCacheTimeAloneRegistersNothing() {
    runner
        .withPropertyValues("extras.dependencies.cache=10s")
        .run(context -> assertThat(context).doesNotHaveBean(HealthContributor.class));
  }

  @Test
  void theBuildInfoPropertyRegistersOnlyTheInfoContributor() {
    runner
        .withPropertyValues("extras.build-info.enabled=true")
        .run(
            context -> {
              assertThat(context).hasSingleBean(BuildInfoContributor.class);
              assertThat(context).doesNotHaveBean(HealthContributor.class);
            });
  }

  @Test
  void theMigrationsPropertyNeedsAFlywayBean() {
    ApplicationContextRunner enabled = runner.withPropertyValues("extras.migrations.enabled=true");
    enabled.run(context -> assertThat(context).doesNotHaveBean(HealthContributor.class));
    enabled
        .withBean(Flyway.class, ExtraActuatorAutoConfigurationTest::flyway)
        .run(context -> assertThat(context).hasSingleBean(MigrationHealthIndicator.class));
  }

  @Test
  void withoutFlywayOnTheClassPathTheOtherContributorsStillWork() {
    runner
        .withClassLoader(new FilteredClassLoader(Flyway.class))
        .withPropertyValues(
            "extras.migrations.enabled=true",
            "extras.build-info.enabled=true",
            "extras.dependencies.billing.url=http://localhost:1/ping")
        .run(
            context -> {
              assertThat(context).hasNotFailed().hasSingleBean(BuildInfoContributor.class);
              assertThat(context).hasBean("dependenciesHealthContributor");
              assertThat(context).doesNotHaveBean("migrationsHealthIndicator");
            });
  }

  @Test
  void anApplicationCanReplaceTheHttpClient() throws IOException {
    DependencyHttpClient own = (url, timeout) -> HealthResponse.answered(204);
    runner
        .withBean(DependencyHttpClient.class, () -> own)
        .withPropertyValues("extras.dependencies.billing.url=http://localhost:1/ping")
        .run(context -> assertThat(context.getBean(DependencyHttpClient.class)).isSameAs(own));
  }

  @Test
  void aWrongUrlStopsTheStartWithoutShowingThePassword() {
    runner
        .withPropertyValues("extras.dependencies.billing.url=ftp://user:secret@host/")
        .run(
            context -> {
              assertThat(context).hasFailed();
              assertThat(context.getStartupFailure())
                  .hasStackTraceContaining("billing")
                  .rootCause()
                  .hasMessageNotContaining("secret");
            });
  }
}
