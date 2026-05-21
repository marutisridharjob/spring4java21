Here's a full breakdown of the architecture and how everything connects.

**Token relay flow**

Every service is both an OAuth2 resource server (validates incoming JWTs) and uses `BearerTokenRelayInterceptor` to extract the validated token from `SecurityContextHolder` and inject it as `Authorization: Bearer <token>` on outbound `RestClient` calls. The same JWT the end user obtained from Keycloak/your auth server travels unchanged through all three hops.

```
Client → [JWT] → request-service:8081 → [same JWT relayed] → processing-service:8082 → [same JWT relayed] → backend-service:8083
```

**Key design decisions**

`BearerTokenRelayInterceptor` uses `AbstractOAuth2TokenAuthenticationToken<?>` pattern matching (Java 21 sealed class switch) — this works for both `JwtAuthenticationToken` and `BearerTokenAuthenticationToken` without casting.

`OAuth2ClientConfig` is included on services 1 and 2 as the `OAuth2AuthorizedClientManager` bean — this gives you a ready alternative if you ever want service-to-service calls to use `client_credentials` grant instead of relaying the user token. Just swap `BearerTokenRelayInterceptor` for `OAuth2ClientHttpRequestInterceptor` in `RestClientConfig`.

`SecurityConfig` on all three services is stateless (`STATELESS` session, CSRF disabled) — essential for JWT-based microservices. The `JwtGrantedAuthoritiesConverter` maps the `roles` claim to `ROLE_` prefixed authorities so `@PreAuthorize("hasRole('USER')")` works on service 1's controller.

**Startup requirement**: all three services need the same `OAUTH2_ISSUER_URI` pointing to your Keycloak realm (or other OIDC provider). Spring auto-fetches the JWKS from `{issuer-uri}/.well-known/openid-configuration` on startup.








All 30 source files across the 3 projects are packed into that zip. The structure inside is:

```
microservices/
├── request-service/         ← Port 8081
│   ├── pom.xml
│   └── src/main/
│       ├── resources/application.yml
│       └── java/com/example/requestservice/
│           ├── config/  SecurityConfig, OAuth2ClientConfig,
│           │            BearerTokenRelayInterceptor, RestClientConfig
│           ├── controller/RequestController
│           ├── dto/     RequestDto, ResponseDto
│           └── service/ RequestService
│
├── processing-service/      ← Port 8082
│   └── (same layout, calls backend-service)
│
└── backend-service/         ← Port 8083
    └── (resource-server only, no RestClient)
```

To get started, set `OAUTH2_ISSUER_URI` to your Keycloak/OIDC realm URL in each service's `application.yml` (or as an env var), then `mvn spring-boot:run` each one in order — backend first, then processing, then request.