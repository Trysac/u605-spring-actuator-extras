# spring-actuator-extras

Spring Boot auto-configuration that adds three opt-in Actuator contributors: the health of the HTTP
services your application depends on, the build and commit in `/actuator/info`, and pending Flyway
migrations.

- **Dependencies**: one health entry per configured URL, with a timeout, a cache and optional
  dependencies that never take the application down.
- **Build information**: `version`, `commit` and `time` under the `build` key of the info endpoint.
- **Migrations**: `OUT_OF_SERVICE` while a Flyway migration is not applied.

Nothing is registered until its property is set.

## Requirements

Java 21 or later and Spring Boot 4.0 or later (built and tested with 4.2.1). Flyway is optional:
without it on the class path the migrations contributor is not registered.

The library's `pom.xml` imports `tools.jackson:jackson-bom:3.1.10` ahead of the Spring Boot 4.2.1
BOM, which manages `jackson-bom` 3.1.9 with known CVEs (Jackson 3.1.7 and later are clean). This
pin applies only while this library builds. `dependencyManagement` is not inherited by
consumers, so an application on Boot 4.2.1 still resolves Jackson 3.1.9 unless it sets the
property itself:

```xml
<properties>
  <jackson-bom.version>3.1.10</jackson-bom.version>
</properties>
```

This works when the application inherits from `spring-boot-starter-parent`. An application that
imports the Boot BOM without the parent must import `tools.jackson:jackson-bom` itself.

## Install

The library is not published to Maven Central. Install it from the source:

```bash
git clone https://github.com/Trysac/u605-spring-actuator-extras
cd u605-spring-actuator-extras
mvn install
```

Then add the dependency to an application that already has the Actuator and web starters:

```xml
<dependency>
  <groupId>io.github.trysac</groupId>
  <artifactId>spring-actuator-extras</artifactId>
  <version>0.1.0</version>
</dependency>
```

## Usage

```properties
extras.dependencies.cache=10s
extras.dependencies.billing.url=http://localhost:8080/ping
extras.dependencies.billing.timeout=100ms
extras.dependencies.billing.required=false
extras.build-info.enabled=true
extras.migrations.enabled=true
management.endpoint.health.show-details=always
management.endpoints.web.exposure.include=health,info
```

`billing` is a name you choose; repeat the three lines for each dependency. `cache` is reserved, so
a dependency cannot use that name.

| Property | Default | Meaning |
|---|---|---|
| `extras.dependencies.cache` | `10s` | How long a result is reused before the next request |
| `extras.dependencies.<name>.url` | none | `http` or `https` address to check with a `GET` |
| `extras.dependencies.<name>.timeout` | `1s` | Longest time to wait for the response |
| `extras.dependencies.<name>.required` | `true` | When `false`, a failure is reported as `degraded` |
| `extras.build-info.enabled` | `false` | Adds `build` to the info endpoint |
| `extras.migrations.enabled` | `false` | Adds `migrations` to the health endpoint |

### Dependencies

A response with a status from 200 to 399 is `UP`; any other status is `DOWN` with the detail
`status`. A request without a response is `DOWN` with the detail `error`, which is `timeout` when
the time ran out. Redirects are not followed.

When an optional dependency fails, its entry stays `UP` with the detail `degraded: true`, so the
overall health does not change.

User information, the query and the fragment never appear in the health details:
`http://user:pass@host/` is shown as `http://host/`. The user information is sent to the service as
HTTP Basic credentials.

### Build information

`version` and `time` come from `META-INF/build-info.properties`, and `commit` from
`git.properties`, which also gives the commit time when there is no build time. When a file is
missing, its keys are left out. Both files are written by common
Maven and Gradle plugins; this library only reads them.

### Migrations

The `migrations` component is `UP` with `pending` 0 when every migration is applied and
`OUT_OF_SERVICE` with the number of pending migrations otherwise. It needs exactly one `Flyway`
bean, or a primary one.

## Limits

- Checks run in the request that asks for the health, one after another. Their timeouts add up when
  the cache has expired.
- Reactive applications, Liquibase, metrics and new endpoints are out of scope.
- Migrations were tested on H2 only.

## Development

```bash
java scripts/Check.java
```

runs every gate: format, lint, tests with coverage, documentation and security scans. `mvn test`
runs the tests alone; they use a local server and an in-memory database, and no network.

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/SECURITY.md](docs/SECURITY.md).

## License

MIT. See [LICENSE](LICENSE).
