# Use conditional auto-configuration for extra Actuator contributors

Status: accepted (generated, pending human review)

## Context

Spring Boot Actuator lacks out-of-the-box health checks for arbitrary HTTP dependencies, build metadata, and pending Flyway migrations. The library must integrate smoothly without imposing any configuration by default.

## Decision

Implement each contributor as a Spring bean registered inside a conditional auto-configuration class (`ExtraActuatorAutoConfiguration`). Each contributor is gated by its own `extras.*.enabled` property, ensuring opt-in behavior. The dependency health indicator uses a dedicated `DependencyHttpClient` abstraction and a simple in-memory cache to limit external calls.

## Consequences

Users must explicitly enable each feature, preventing unexpected performance overhead. The auto-configuration is self-contained and easy to test with `ApplicationContextRunner`. The `DependencyHttpClient` abstraction allows easy mocking and future extension to other protocols.
