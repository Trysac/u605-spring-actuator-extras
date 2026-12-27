# Testing

`java scripts/Check.java` runs every gate. `mvn test` runs the tests alone.

| Test | What it covers |
|---|---|
| `DependencyHealthIndicatorTest` | Statuses, the timeout, optional dependencies, the cache with an injected clock, and URLs without user information |
| `DependencyPropertiesTest` | Defaults, every value, and the values that are refused |
| `BuildInfoContributorTest` | Both files, missing files and an existing `build` entry |
| `MigrationHealthIndicatorTest` | Applied and pending migrations on H2 |
| `ExtraActuatorAutoConfigurationTest` | Which contributors exist for which properties, and the class path without Flyway |
| `ActuatorMockMvcTest` | `/actuator/health` and `/actuator/info` of a running application |

HTTP checks use a real server on a free local port, and the migrations a real in-memory database.
No test uses the network.
