package io.github.trysac.spring_actuator_extras;

import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Checks a dependency with a GET request of the JDK HTTP client. Redirects are not followed, and
 * user information in the URL is sent as basic authentication.
 */
public final class DefaultDependencyHttpClient implements DependencyHttpClient, AutoCloseable {
  private final HttpClient client = HttpClient.newHttpClient();

  /** Creates the client. */
  public DefaultDependencyHttpClient() {}

  @Override
  public HealthResponse check(URI url, Duration timeout) {
    CompletableFuture<HttpResponse<Void>> pending =
        client.sendAsync(request(url, timeout), HttpResponse.BodyHandlers.discarding());
    try {
      return HealthResponse.answered(
          pending.get(timeout.toNanos(), TimeUnit.NANOSECONDS).statusCode());
    } catch (TimeoutException e) {
      pending.cancel(true);
      return HealthResponse.failed("timeout");
    } catch (ExecutionException e) {
      return HealthResponse.failed(reason(e.getCause()));
    } catch (InterruptedException e) {
      pending.cancel(true);
      Thread.currentThread().interrupt();
      return HealthResponse.failed("interrupted");
    }
  }

  /** Stops the client and any request that is still running. */
  @Override
  public void close() {
    client.shutdownNow();
  }

  private static HttpRequest request(URI url, Duration timeout) {
    HttpRequest.Builder request = HttpRequest.newBuilder(url).timeout(timeout).GET();
    String user = url.getUserInfo();
    if (user != null) {
      String token = Base64.getEncoder().encodeToString(user.getBytes(StandardCharsets.UTF_8));
      request.header("Authorization", "Basic " + token);
    }
    return request.build();
  }

  private static String reason(Throwable cause) {
    if (cause instanceof HttpTimeoutException) {
      return "timeout";
    }
    return cause instanceof ConnectException ? "connection failed" : "request failed";
  }
}
