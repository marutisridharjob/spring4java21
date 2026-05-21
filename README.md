# spring4java21


Below are minimal, working examples for three Spring Boot 4.0 microservices (Java 21) that authenticate incoming requests (as resource servers) and forward the same bearer token when calling the next service (token relay). Each project includes the main app, security configuration, controller, DTO, and application.yml. I use WebClient to call downstream services and explicitly copy the incoming Authorization header (token relay). This approach preserves the original authentication across microservices. Replace package names, authority/jwk URIs, and ports with your real values.

Notes:
- All three apps are Resource Servers (validate incoming JWT).
- Service1 receives RequestDto, authenticates, forwards to Service2 with same Bearer token.
- Service2 authenticates, forwards to Service3 with same Bearer token.
- Service3 authenticates and returns a response.
- I show Maven (pom.xml). If you prefer Gradle, tell me and I'll convert.

SERVICE 1 (gateway -> calls service2)
- Port: 8081

pom.xml
```xml
<project xmlns="http://maven.apache.org/POM/4.0.0" ...>
  <modelVersion>4.0.0</modelVersion>
  <groupId>com.example</groupId>
  <artifactId>service1</artifactId>
  <version>0.0.1-SNAPSHOT</version>
  <properties>
    <java.version>21</java.version>
    <spring.boot.version>4.0.0</spring.boot.version>
  </properties>
  <dependencyManagement>
    <dependencies>
      <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-dependencies</artifactId>
        <version>${spring.boot.version}</version>
        <type>pom</type>
        <scope>import</scope>
      </dependency>
    </dependencies>
  </dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-oauth2-resource-server</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-oauth2-client</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-webflux</artifactId>
    </dependency>
  </dependencies>
  <build>
    <plugins>
      <plugin>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-maven-plugin</artifactId>
      </plugin>
    </plugins>
  </build>
</project>
```

src/main/resources/application.yml
```yaml
server:
  port: 8081

spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: https://YOUR-ISSUER/.well-known/jwks.json
# URL of service2
services:
  service2:
    base-url: http://localhost:8082
```

src/main/java/com/example/service1/Service1Application.java
```java
package com.example.service1;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
@SpringBootApplication
public class Service1Application {
  public static void main(String[] args) {
    SpringApplication.run(Service1Application.class, args);
  }
}
```

src/main/java/com/example/service1/config/SecurityConfig.java
```java
package com.example.service1.config;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
@Configuration
public class SecurityConfig {
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
          .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
          .oauth2ResourceServer(oauth2 -> oauth2.jwt());
        return http.build();
    }
}
```

src/main/java/com/example/service1/config/WebClientConfig.java
```java
package com.example.service1.config;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;
@Configuration
public class WebClientConfig {
    @Bean
    public WebClient webClient(WebClient.Builder builder) {
        return builder.build();
    }
}
```

src/main/java/com/example/service1/controller/RequestDto.java
```java
package com.example.service1.controller;
public record RequestDto(String a, String b, String c, String d) {}
```

src/main/java/com/example/service1/controller/Service1Controller.java
```java
package com.example.service1.controller;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api")
public class Service1Controller {
    private final WebClient webClient;
    private final String service2Base;

    public Service1Controller(WebClient webClient, @Value("${services.service2.base-url}") String service2Base) {
        this.webClient = webClient;
        this.service2Base = service2Base;
    }

    @PostMapping("/process")
    public Mono<String> process(@RequestBody RequestDto dto, Authentication authentication) {
        // Extract incoming bearer token if present and forward it
        String authHeader = extractBearer(authentication);
        return webClient.post()
                .uri(service2Base + "/api/forward")
                .headers(h -> { if (authHeader != null) h.set(HttpHeaders.AUTHORIZATION, authHeader); })
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(dto)
                .retrieve()
                .bodyToMono(String.class);
    }

    private String extractBearer(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwtToken) {
            return "Bearer " + jwtToken.getToken().getTokenValue();
        }
        // If other token types or header propagation needed, extend here
        return null;
    }
}
```

SERVICE 2 (intermediate -> calls service3)
- Port: 8082

pom.xml
- Same dependencies as service1 (change artifactId to service2)

application.yml
```yaml
server:
  port: 8082

spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: https://YOUR-ISSUER/.well-known/jwks.json

services:
  service3:
    base-url: http://localhost:8083
```

Main, SecurityConfig, WebClientConfig: same as service1 (adjust package names).

src/main/java/com/example/service2/controller/Service2Controller.java
```java
package com.example.service2.controller;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api")
public class Service2Controller {
    private final WebClient webClient;
    private final String service3Base;

    public Service2Controller(WebClient webClient, @Value("${services.service3.base-url}") String service3Base) {
        this.webClient = webClient;
        this.service3Base = service3Base;
    }

    @PostMapping("/forward")
    public Mono<String> forward(@RequestBody com.example.service1.controller.RequestDto dto, Authentication authentication) {
        String authHeader = extractBearer(authentication);
        // Do some processing if needed, then call service3
        return webClient.post()
                .uri(service3Base + "/api/final")
                .headers(h -> { if (authHeader != null) h.set(HttpHeaders.AUTHORIZATION, authHeader); })
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(dto)
                .retrieve()
                .bodyToMono(String.class);
    }

    private String extractBearer(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwtToken) {
            return "Bearer " + jwtToken.getToken().getTokenValue();
        }
        return null;
    }
}
```

SERVICE 3 (final)
- Port: 8083

pom.xml
- Same dependencies, artifactId service3

application.yml
```yaml
server:
  port: 8083

spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: https://YOUR-ISSUER/.well-known/jwks.json
```

Main and SecurityConfig same pattern.

src/main/java/com/example/service3/controller/Service3Controller.java
```java
package com.example.service3.controller;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import com.example.service1.controller.RequestDto;

@RestController
@RequestMapping("/api")
public class Service3Controller {
    @PostMapping("/final")
    public String finalEndpoint(@RequestBody RequestDto dto, Authentication authentication) {
        // authentication is validated by the resource server config
        String subject = "unknown";
        if (authentication instanceof JwtAuthenticationToken jwt) {
            subject = jwt.getToken().getSubject();
        }
        return "Processed by service3 for user=" + subject + " with data: " + dto;
    }
}
```

What this does and how to adapt
- Each service is a resource server and will validate incoming JWT using jwk-set-uri.
- Token relay: we extract the incoming Jwt token (JwtAuthenticationToken) and set the Authorization header on WebClient calls so downstream receives the same Bearer token.
- If you need an OAuth2 client (client credentials) to call downstream rather than token relay, you can add spring.security.oauth2.client.registration and use OAuth2AuthorizedClientManager with ServerOAuth2AuthorizedClientExchangeFilterFunction. Tell me if you want the sample for client-credentials or using authorized client manager.
- Error handling, timeouts, and metrics are omitted for brevity.

If you want, I can:
- Provide full ready-to-run Git repo structure and exact files,
- Convert to Gradle,
- Add OAuth2 client-credentials example or use Spring's OAuth2AuthorizedClientExchangeFilterFunction instead of manual header copy,
- Show how to forward opaque tokens (introspection) or propagate user principal via headers.




Here’s a concise troubleshooting checklist and actionable steps for two common problems: (A) authentication not being passed to the next service (token relay fails), and (B) controller returns null / downstream call not executed.

A. Token relay fails (downstream receives no/invalid token)
1. Confirm incoming request has Authorization header
   - Use curl or httpie against service1:
     curl -v -H "Authorization: Bearer <token>" -X POST http://localhost:8081/api/process -d '{"a":"x","b":"y","c":"z","d":"w"}' -H "Content-Type: application/json"
   - Check server access logs for Authorization presence (or tcpdump).

2. Verify authentication object is present in controller
   - Log Authentication class and token value in service1 controller:
     log.debug("auth={} principal={} tokenPresent={}", auth.getClass(), auth.getName(), (auth instanceof JwtAuthenticationToken ? ((JwtAuthenticationToken)auth).getToken().getTokenValue()!=null : false));
   - If null, resource-server validation failed before controller — see step 4.

3. Check how you extract and forward the token
   - Ensure you use JwtAuthenticationToken.getToken().getTokenValue() and set header "Authorization: Bearer <token>".
   - If using WebClient filters, ensure filter runs for the correct request and header name is correct (case-insensitive).

4. Validate resource-server JWT configuration
   - jwk-set-uri is correct and reachable from each service.
   - Validate issuer/audience claims expected by Spring (spring.security.oauth2.resourceserver.jwt.issuer-uri or jwk-set-uri).
   - Look for exceptions in logs: JwtException, InvalidClaimException, JwtValidationException.

5. Confirm token type and scope
   - If token is opaque, resource server may validate via introspection; confirm introspection endpoint and client credentials configured.
   - If downstream expects different scopes/claims, token may be rejected. Inspect token contents (jwt.io or JWT decoder).

6. WebClient usage specifics
   - If using a shared WebClient with Reactor context, ensure you don’t lose the Authentication in reactive context.
   - If you rely on ServerWebExchange or ServletRequest, forward header explicitly rather than relying on context propagation.
   - For OAuth2AuthorizedClientExchangeFilterFunction vs manual header: pick one. If manual, ensure header is added before body().

7. Network / proxy / gateway stripping header
   - Intermediate proxies (nginx, API gateway) may strip Authorization. Check proxy config and request traces.
   - If using CORS and browser, Authorization may be blocked by preflight — verify server accepts Authorization in Access-Control-Allow-Headers.

8. Large header or cookie issues
   - Headers too long can be dropped. Check upstream limits.

9. Inspect downstream logs
   - Service2/service3 logs should indicate if Authorization header present; add logging in controller to print request headers (safely, avoid full token in production).

10. Reproduce locally with direct request to service2
   - Call service2 directly with the same Authorization header to isolate whether service1 forwarding is the problem:
     curl -v -H "Authorization: Bearer <token>" -X POST http://localhost:8082/api/forward ...

B. Response body null / next service not called
1. Check WebClient response handling
   - If you use retrieve().bodyToMono(String.class), ensure upstream returned body and no exceptions were thrown.
   - Add .onStatus(...) logging and do .doOnError(...) to catch exceptions.

2. Enable TRACE logging for WebClient and Reactor Netty
   - application.yml:
     logging.level.reactor.netty.http.client.HttpClient=TRACE
     logging.level.org.springframework.web.reactive.function.client.ExchangeFunctions=TRACE
     logging.level.org.springframework.web.reactive.function.client.ExchangeStrategies=TRACE
   - Examine request/response exchange to confirm whether the call was made.

3. Check for short-circuiting in controller/service
   - Ensure no early return or exception handler returns null.
   - Add logs before and after the webClient call:
     log.debug("Calling service2 with dto={}", dto);
     ... webClient...
     .doOnSubscribe(s-> log.debug("subscribe"))
     .doOnSuccess(r-> log.debug("success: {}", r))
     .doOnError(e-> log.warn("error", e));

4. Reactor subscription missing (reactive endpoint)
   - If controller returns Mono/Flux, ensure you return the reactive pipeline, not call .subscribe() and return void or null.
   - If controller is imperative (non-reactive) but uses WebClient, call .block() (only for simple apps) or use WebClient in a non-blocking controller by returning Mono.

5. Exception handling and filter chains
   - Security exception or AccessDenied may occur before call; add an error controller or global exception handler to log exceptions.
   - Look for AuthenticationPrincipal argument resolving failures.

6. Timeouts and retries
   - WebClient may time out; check client timeouts and reactor netty logs. Set larger timeouts temporarily to test.

7. Serialization / DTO mismatch
   - If request body to downstream is malformed, server may reject and return 4xx with empty body. Inspect raw request body and Content-Type.
   - Enable server logs to print request body or use a proxy (mitmproxy) to capture payload.

8. Circuit breakers / caches
   - If you use resilience libs (resilience4j), a circuit breaker may short-circuit and return null or fallback. Check their metrics and logs.

9. Health checks and port misconfiguration
   - Ensure service2 URL is correct (host/port/path). 404/connection refused can result in no body. Use curl to hit the exact URI.

Quick prioritized debug plan (minimal steps)
1. Call service1 with curl and -v to confirm Authorization present.
2. Add debug logs in service1 controller to print Authentication and before/after WebClient call.
3. Enable WebClient TRACE logging to see if an outbound request is made.
4. Call service2 directly with the same token to verify service2 behavior.
5. Check service2 logs to verify receipt of header and whether it calls service3.
6. If still failing, capture traffic with tcpdump or a local proxy to inspect headers.

If you want, send:
- snippets of your controller/WebClient code for the relevant service,
- logs around the request with logging at DEBUG/TRACE for WebClient and security,
and I’ll point to the exact likely issue and a patch.




Below are minimal, focused code changes you can apply depending on whether your controllers are servlet (imperative) or reactive. They fix the two common problems: (A) token not forwarded, and (B) downstream call not executed (null response).

1) Imperative / MVC controllers (Servlet stack)
- Read the incoming Authorization header directly from HttpServletRequest and set it on WebClient request.

Controller change:
```java
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class Service1Controller {

    private final WebClient webClient;
    private final String service2Base;

    public Service1Controller(WebClient webClient, @Value("${services.service2.base-url}") String service2Base) {
        this.webClient = webClient;
        this.service2Base = service2Base;
    }

    @PostMapping("/process")
    public Mono<String> process(@RequestBody RequestDto dto, HttpServletRequest request) {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        return webClient.post()
                .uri(service2Base + "/api/forward")
                .headers(h -> { if (authHeader != null) h.set(HttpHeaders.AUTHORIZATION, authHeader); })
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(dto)
                .retrieve()
                .onStatus(s -> s.is4xxClientError() || s.is5xxServerError(),
                          resp -> resp.bodyToMono(String.class).flatMap(b -> Mono.error(new RuntimeException("Downstream error: " + b))))
                .bodyToMono(String.class);
    }
}
```
Notes:
- This guarantees the exact header value is forwarded (no reliance on Authentication extraction).
- The onStatus block helps avoid swallowing errors into null responses.

2) Reactive controllers (WebFlux stack)
- Use ReactiveSecurityContextHolder or a WebClient ExchangeFilter that adds the current bearer token from the SecurityContext.

ExchangeFilterFunction approach (register once in WebClient builder):
```java
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import reactor.core.publisher.Mono;

@Bean
public WebClient webClient(WebClient.Builder builder) {
    ExchangeFilterFunction relayAuth = (req, next) ->
        ReactiveSecurityContextHolder.getContext()
            .map(ctx -> ctx.getAuthentication())
            .filter(a -> a instanceof JwtAuthenticationToken)
            .map(a -> "Bearer " + ((JwtAuthenticationToken) a).getToken().getTokenValue())
            .flatMap(token -> next.exchange(ClientRequest.from(req).headers(h -> h.set(HttpHeaders.AUTHORIZATION, token)).build()));
    return builder.filter(relayAuth).build();
}
```
Controller:
- Return the Mono pipeline directly (do not call subscribe() or block()).

3) Ensure resource-server config is correct and exceptions are surfaced
- Add an onStatus handler (shown above) to convert 4xx/5xx into exceptions instead of empty bodies.
- Enable logging for WebClient to see request/response:
application.yml
```yaml
logging:
  level:
    org.springframework.web.reactive.function.client.ExchangeFunctions: DEBUG
    reactor.netty.http.client.HttpClient: DEBUG
```

4) Defensive fixes to avoid null responses
- Always return the reactive pipeline (Mono/Flux) or explicitly block and handle exceptions in imperative controllers:
imperative blocking example (if you must block):
```java
String result = webClient.post()...
        .retrieve()
        .bodyToMono(String.class)
        .block(); // catch and handle exceptions
if (result == null) throw new IllegalStateException("Downstream returned empty body");
return result;
```

5) Validate opaque tokens (if used)
- If tokens are opaque, configure introspection in each service:
application.yml
```yaml
spring:
  security:
    oauth2:
      resourceserver:
        opaquetoken:
          introspection-uri: https://auth.example.com/introspect
          client-id: client
          client-secret: secret
```

6) Quick debug logging to add temporarily
- Log incoming Authorization header and Authentication presence in controller:
```java
log.debug("Incoming Authorization: {}", request.getHeader(HttpHeaders.AUTHORIZATION));
log.debug("Authentication: {}", SecurityContextHolder.getContext().getAuthentication());
```
(or ReactiveSecurityContextHolder for WebFlux)

Summary / Which change to make:
- If you use Spring MVC: implement change (1) — read Authorization header from HttpServletRequest and forward it.
- If you use WebFlux: implement change (2) — add an ExchangeFilterFunction using ReactiveSecurityContextHolder that injects the Authorization header.
- Add onStatus handling, logging, and do not subscribe() or block() unexpectedly in reactive endpoints.

If you paste the controller + WebClient code for the service that fails, I’ll mark the exact lines to change.