# Security notes

- Health details show the scheme, host, port and path of a dependency. User information, the query
  and the fragment are removed.
- User information in a URL is sent to that service as HTTP Basic credentials. Over `http` they
  travel in clear text: use `https`.
- An invalid dependency stops the start with a message that names the dependency, not its URL.
- A failed request reports a short fixed reason, never the message of the exception.
- Redirects are not followed, so credentials are not sent to another host.
- Dependencies: the library pins `tools.jackson:jackson-bom` to 3.1.10 because Boot 4.2.1 brings
  Jackson 3.1.9 with known CVEs. `dependencyManagement` does not reach consumers: an application
  must set `jackson-bom.version` to 3.1.10 (or later) itself. See README.
- The addresses come from the configuration of the application, never from a request.
- Health details can reveal internal host names. Keep `management.endpoint.health.show-details` at
  `when-authorized`, or protect the endpoint, when it can be reached from outside.
