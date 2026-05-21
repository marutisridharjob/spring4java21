Building a secure token relay pipeline in a microservice ecosystem means ensuring that an incoming OAuth2 token securely propagates across sequential downstream calls.

In **Spring Boot 4.0.0** and **Spring Security 7.0**, `RestClient` is preferred over the older `RestTemplate`. Setting up token propagation relies on creating an authorized client manager that can extract the currently authenticated context and pass it forward.

---

## 🛠️ Shared Setup & Data Transfer Object

First, define the `RequestDto` that flows through your pipeline. Since this class is used across your services, keep it simple and clean.

```java
package com.example.shared.dto;

import jakarta.validation.constraints.NotBlank;

public record RequestDto(
    @NotBlank String param1,
    @NotBlank String param2,
    @NotBlank String param3,
    @NotBlank String param4
) {}

```

---

## 🚀 Microservice 1: Edge API Gateway / Consumer-Facing

Microservice 1 acts as both an **OAuth2 Resource Server** (to validate incoming tokens) and an **OAuth2 Client** (to pass tokens forward to Microservice 2).

### 1. Configuration (`application.yml`)

```yaml
server:
  port: 8081

spring:
  application:
    name: microservice-1
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: http://localhost:8080/realms/myrealm
      client:
        registration:
          microservice-2-client:
            provider: my-idp
            client-id: microservice-1-client
            client-secret: top-secret-1
            authorization-grant-type: authorization_code
        provider:
          my-idp:
            issuer-uri: http://localhost:8080/realms/myrealm

```

### 2. OAuth2 Client Configuration & Interceptor

```java
package com.example.ms1.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.client.OAuth2ClientHttpRequestInterceptor;
import org.springframework.web.client.RestClient;

@Configuration
public class ClientConfig {

    @Bean
    public OAuth2AuthorizedClientManager authorizedClientManager(
            ClientRegistrationRepository clientRegistrationRepository,
            OAuth2AuthorizedClientRepository authorizedClientRepository) {

        var authorizedClientProvider = OAuth2AuthorizedClientProviderBuilder.builder()
                .authorizationCode()
                .refreshToken()
                .build();

        var authorizedClientManager = new DefaultOAuth2AuthorizedClientManager(
                clientRegistrationRepository, authorizedClientRepository);
        authorizedClientManager.setAuthorizedClientProvider(authorizedClientProvider);

        return authorizedClientManager;
    }

    @Bean
    public RestClient restClient(OAuth2AuthorizedClientManager authorizedClientManager) {
        // Built-in interceptor in Spring Security 7.x handles OAuth2 propagation seamlessly for RestClient
        var oauth2Interceptor = new OAuth2ClientHttpRequestInterceptor(authorizedClientManager);

        return RestClient.builder()
                .baseUrl("http://localhost:8082")
                .requestInterceptor(oauth2Interceptor)
                .build();
    }
}

```

### 3. Security Configuration

```java
package com.example.ms1.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/ms1/**").authenticated()
                .anyRequest().denyAll()
            )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
            .oauth2Client(Customizer.withDefaults());
        
        return http.build();
    }
}

```

### 4. Controller

```java
package com.example.ms1.controller;

import com.example.shared.dto.RequestDto;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.web.client.OAuth2ClientHttpRequestInterceptor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

@RestController
@RequestMapping("/api/ms1")
public class Microservice1Controller {

    private final RestClient restClient;

    public Microservice1Controller(RestClient restClient) {
        this.restClient = restClient;
    }

    @PostMapping("/process")
    public ResponseEntity<String> handleRequest(@RequestBody RequestDto dto) {
        // Direct execution dynamically triggers token propagation context via the interceptor
        String response = restClient.post()
                .uri("/api/ms2/process")
                .body(dto)
                // Appends attributes telling the interceptor which client registration configuration to apply
                .attributes(OAuth2ClientHttpRequestInterceptor.clientRegistrationId("microservice-2-client"))
                .retrieve()
                .body(String.class);

        return ResponseEntity.ok("MS1 processed. Downstream message: " + response);
    }
}

```

---

## 🔄 Microservice 2: The Core Intermediary

Microservice 2 accepts requests from Microservice 1 and forwards them to Microservice 3. This is a pure **Token Relay** scenario. Rather than requesting a *new* token using Client Credentials, we extract the existing JWT bearer token from the inbound request security context and push it down the line.

### 1. Configuration (`application.yml`)

```yaml
server:
  port: 8082

spring:
  application:
    name: microservice-2
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: http://localhost:8080/realms/myrealm

```

### 2. Relay Interceptor & Client Configuration

```java
package com.example.ms2.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.client.RestClient;

import java.io.IOException;

@Configuration
public class RelayClientConfig {

    @Bean
    public RestClient restClient() {
        return RestClient.builder()
                .baseUrl("http://localhost:8083")
                .requestInterceptor(new TokenRelayInterceptor())
                .build();
    }

    private static class TokenRelayInterceptor implements ClientHttpRequestInterceptor {
        @Override
        public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            
            if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
                request.getHeaders().setBearerAuth(jwt.getTokenValue());
            }
            
            return execution.execute(request, body);
        }
    }
}

```

### 3. Security Config & Controller

```java
// Security Config matches MS1 but strictly strips out the .oauth2Client() footprint
// Controller maps directly to catch MS1 and fire off to MS3

@RestController
@RequestMapping("/api/ms2")
public class Microservice2Controller {

    private final RestClient restClient;

    public Microservice2Controller(RestClient restClient) {
        this.restClient = restClient;
    }

    @PostMapping("/process")
    public ResponseEntity<String> forwardRequest(@RequestBody RequestDto dto) {
        String response = restClient.post()
                .uri("/api/ms3/finalize")
                .body(dto)
                .retrieve()
                .body(String.class);

        return ResponseEntity.ok("MS2 relayed. Destination response: " + response);
    }
}

```

---

## 🎯 Microservice 3: The Target Processor

Microservice 3 acts purely as an OAuth2 Resource Server. It processes the payload after parsing and validating the original token claims passed through the cascade.

### 1. Configuration (`application.yml`)

```yaml
server:
  port: 8083

spring:
  application:
    name: microservice-3
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: http://localhost:8080/realms/myrealm

```

### 2. Controller

```java
package com.example.ms3.controller;

import com.example.shared.dto.RequestDto;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ms3")
public class Microservice3Controller {

    @PostMapping("/finalize")
    public ResponseEntity<String> finalizeRequest(@RequestBody RequestDto dto, @AuthenticationPrincipal Jwt jwt) {
        String user = jwt.getClaimAsString("preferred_username");
        
        return ResponseEntity.ok(String.format(
            "Execution finalized for user [%s]. Arguments received correctly: %s, %s, %s, %s",
            user, dto.param1(), dto.param2(), dto.param3(), dto.param4()
        ));
    }
}

```

---

## 🔍 Troubleshooting Token Relay Failures

When microservice-to-microservice authentication breaks down, it almost always drops into one of these three buckets:

### 1. Thread Context Cleansing (The Async Trap)

If you try to make your downstream rest calls inside a `@Async` method, a reactive block (`Mono`/`Flux`), or a custom managed thread pool, the `SecurityContextHolder` will look empty.

* **The Root Cause:** By default, `SecurityContextHolder` uses a `ThreadLocal` storage strategy.
* **The Fix:** Switch the security context strategy to inherit across parent-child threads upon startup inside your initialization method:
```java
System.setProperty(SecurityContextHolder.SYSTEM_PROPERTY, SecurityContextHolder.MODE_INHERITABLETHREADLOCAL);

```



### 2. Token Lifetime Expiry Downstream

If Microservice 1 processes a long-running operational payload, the token might expire mid-flight before it hits Microservice 3.

* **The Root Cause:** Token validation checks the `exp` claim at each hop.
* **The Fix:** For deep architectural graphs, transition Microservice 2 away from an end-to-end Token Relay system to an **OAuth2 Client Credentials Grant**. This lets Microservice 2 acquire its own system-level token using its identity profile to make calls to Microservice 3, bypassing the user's expiration limits.

### 3. Missing `ClientRegistrationRepository` Context

If you see an error indicating that no client configuration could be found for `microservice-2-client`, Spring cannot resolve the explicit token credentials context.

* **The Root Cause:** The attribute parameters inside the request sequence do not match the target registration keys declared in your properties block.
* **The Fix:** Ensure that `.attributes(OAuth2ClientHttpRequestInterceptor.clientRegistrationId("..."))` perfectly matches the entry identifier configuration defined under `spring.security.oauth2.client.registration` inside your configuration profiles.

```

```