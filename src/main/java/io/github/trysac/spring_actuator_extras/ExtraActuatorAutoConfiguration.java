package io.github.trysac.spring_actuator_extras;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionMessage;
import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.boot.health.contributor.CompositeHealthContributor;
import org.springframework.boot.health.contributor.HealthContributor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.type.AnnotatedTypeMetadata;

/** Registers each contributor when its properties under {@code extras} are set. */
@AutoConfiguration(
    afterName = "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration")
public final class ExtraActuatorAutoConfiguration {

  /** Creates the configuration. */
  public ExtraActuatorAutoConfiguration() {}

  @Configuration(proxyBeanMethods = false)
  @Conditional(OnDependency.class)
  static class DependenciesConfiguration {

    @Bean
    @ConditionalOnMissingBean(DependencyHttpClient.class)
    DefaultDependencyHttpClient dependencyHttpClient() {
      return new DefaultDependencyHttpClient();
    }

    @Bean
    @ConditionalOnMissingBean(name = "dependenciesHealthContributor")
    CompositeHealthContributor dependenciesHealthContributor(
        Environment environment, DependencyHttpClient client) {
      DependencyProperties properties = DependencyProperties.from(environment);
      Map<String, HealthContributor> indicators = new LinkedHashMap<>();
      properties
          .dependencies()
          .forEach(
              (name, dependency) ->
                  indicators.put(
                      name,
                      new DependencyHealthIndicator(
                          dependency, properties.cache(), Clock.systemUTC(), client)));
      return CompositeHealthContributor.fromMap(indicators);
    }
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnProperty("extras.build-info.enabled")
  static class BuildInfoConfiguration {

    // Spring Boot has its own bean "buildInfoContributor", so this one needs another name.
    @Bean
    @ConditionalOnMissingBean
    BuildInfoContributor extrasBuildInfoContributor(ResourceLoader resources) {
      return new BuildInfoContributor(resources);
    }
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass(Flyway.class)
  @ConditionalOnProperty("extras.migrations.enabled")
  static class MigrationsConfiguration {

    @Bean
    @ConditionalOnSingleCandidate(Flyway.class)
    @ConditionalOnMissingBean
    MigrationHealthIndicator migrationsHealthIndicator(Flyway flyway) {
      return new MigrationHealthIndicator(flyway);
    }
  }

  static final class OnDependency extends SpringBootCondition {
    @Override
    public ConditionOutcome getMatchOutcome(
        ConditionContext context, AnnotatedTypeMetadata metadata) {
      boolean found = !DependencyProperties.from(context.getEnvironment()).dependencies().isEmpty();
      ConditionMessage.Builder message = ConditionMessage.forCondition("Extra dependencies");
      return new ConditionOutcome(
          found, message.because(found ? "found a dependency" : "found no dependency"));
    }
  }
}
