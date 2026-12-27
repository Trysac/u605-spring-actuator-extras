package io.github.trysac.spring_actuator_extras;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** A whole application with the three contributors, found by Spring Boot itself. */
@SpringBootTest(
    classes = ActuatorMockMvcTest.Application.class,
    properties = {
      "spring.datasource.url=jdbc:h2:mem:endpoints;DB_CLOSE_DELAY=-1",
      "management.endpoints.web.exposure.include=health,info",
      "management.endpoint.health.show-details=always",
      "management.health.diskspace.enabled=false",
      "extras.build-info.enabled=true",
      "extras.migrations.enabled=true"
    })
@AutoConfigureMockMvc
class ActuatorMockMvcTest {
  private static LocalServer server;

  @Autowired private MockMvc mvc;

  @BeforeAll
  static void startServer() throws IOException {
    server = LocalServer.answering(200);
  }

  @AfterAll
  static void stopServer() {
    server.close();
  }

  @DynamicPropertySource
  static void dependency(DynamicPropertyRegistry registry) {
    registry.add("extras.dependencies.billing.url", () -> server.url());
  }

  @Test
  void healthShowsTheDependenciesAndTheMigrations() throws Exception {
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.components.dependencies.components.billing.status").value("UP"))
        .andExpect(
            jsonPath("$.components.dependencies.components.billing.details.status").value(200))
        .andExpect(jsonPath("$.components.migrations.status").value("UP"))
        .andExpect(jsonPath("$.components.migrations.details.pending").value(0));
  }

  @Test
  void infoShowsTheBuild() throws Exception {
    mvc.perform(get("/actuator/info"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.build.version").value("1.0.0"))
        .andExpect(jsonPath("$.build.commit").value("abcdef1234567890"))
        .andExpect(jsonPath("$.build.time").value("2023-01-01T00:00:00Z"));
  }

  @SpringBootConfiguration
  @EnableAutoConfiguration
  static class Application {
    @Bean(initMethod = "migrate")
    Flyway flyway(DataSource dataSource) {
      return Flyway.configure()
          .dataSource(dataSource)
          .locations("classpath:db/migration/two")
          .load();
    }
  }
}
