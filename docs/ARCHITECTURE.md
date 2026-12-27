# Architecture

The library is one Spring Boot auto-configuration and the contributors it registers. It adds no
endpoint and starts no thread of its own.

## Classes

| Class | Role |
|---|---|
| `ExtraActuatorAutoConfiguration` | Registers each contributor when its property is set |
| `DependencyProperties` | Reads and validates `extras.dependencies.*` |
| `DependencyHealthIndicator` | Checks one URL and caches the result |
| `DependencyHttpClient` | The request behind a check; replace it with your own bean |
| `DefaultDependencyHttpClient` | The default client, on the JDK `HttpClient` |
| `HealthResponse` | A status, or the reason there is none |
| `BuildInfoContributor` | Adds `build` to the info endpoint |
| `MigrationHealthIndicator` | Counts pending Flyway migrations |

## When each contributor is registered

- `dependencies`: at least one `extras.dependencies.<name>` property exists.
- `build`: `extras.build-info.enabled` is `true`.
- `migrations`: `extras.migrations.enabled` is `true`, Flyway is on the class path and there is one
  `Flyway` bean, or a primary one.

Spring Boot finds the auto-configuration through
`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`.

## Decisions

- **Properties are read from the environment, not from a `@ConfigurationProperties` bean.** The
  dependency names sit beside `cache` under one prefix, so the names are found first and each one is
  bound alone. A wrong value stops the start, and the message names the dependency without its URL.
- **One lock per dependency.** Calls that arrive together make one request and share its result. A
  slow service delays its own entry only by its timeout.
- **The cache starts when the check ends**, so a slow answer is not already old when it is stored.
  An interrupted check is not stored.
- **An optional dependency that fails stays `UP`** with the detail `degraded`. Spring Boot derives
  the overall health from the statuses, so a separate status would need a change in the application.
- **Redirects are not followed.** A health address that redirects elsewhere would hide which service
  answered, and could send the check to another host.
- **The build contributor adds to an existing `build` entry** instead of replacing it, because Spring
  Boot has a contributor that uses the same key.
