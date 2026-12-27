package io.github.trysac.spring_actuator_extras;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/** Outcome of one request to a dependency: either an HTTP status or the reason there is none. */
public final class HealthResponse {
  private final OptionalInt status;
  private final Optional<String> error;

  private HealthResponse(OptionalInt status, Optional<String> error) {
    this.status = status;
    this.error = error;
  }

  /**
   * Creates the outcome of a request that was answered.
   *
   * @param status the HTTP status code
   * @return the outcome
   */
  public static HealthResponse answered(int status) {
    return new HealthResponse(OptionalInt.of(status), Optional.empty());
  }

  /**
   * Creates the outcome of a request that was not answered.
   *
   * @param error a short reason that is safe to show, such as {@code timeout}
   * @return the outcome
   */
  public static HealthResponse failed(String error) {
    return new HealthResponse(OptionalInt.empty(), Optional.of(Objects.requireNonNull(error)));
  }

  /**
   * Tells whether the dependency answered with a success or redirect status.
   *
   * @return {@code true} for statuses 200 to 399
   */
  public boolean isUp() {
    return status.isPresent() && status.getAsInt() >= 200 && status.getAsInt() < 400;
  }

  /**
   * Returns the HTTP status.
   *
   * @return the status, empty when nothing answered
   */
  public OptionalInt status() {
    return status;
  }

  /**
   * Returns the reason there is no answer.
   *
   * @return the reason, empty when the dependency answered
   */
  public Optional<String> error() {
    return error;
  }
}
