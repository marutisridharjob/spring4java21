package com.example.requestservice.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.AbstractOAuth2TokenAuthenticationToken;

import java.io.IOException;

/**
 * ClientHttpRequestInterceptor that propagates the incoming JWT Bearer token
 * to all downstream REST calls made via RestClient.
 *
 * Extracts the OAuth2 token from SecurityContextHolder (set by Spring Security
 * after validating the incoming JWT) and attaches it as:
 *   Authorization: Bearer <token>
 *
 * This ensures the same user identity is preserved across the entire
 * microservice call chain without requiring re-authentication.
 */
@Slf4j
public class BearerTokenRelayInterceptor implements ClientHttpRequestInterceptor {

    @Override
    public ClientHttpResponse intercept(
            HttpRequest request,
            byte[] body,
            ClientHttpRequestExecution execution) throws IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth instanceof AbstractOAuth2TokenAuthenticationToken<?> tokenAuth) {
            String token = tokenAuth.getToken().getTokenValue();
            request.getHeaders().setBearerAuth(token);
            log.debug("Relaying Bearer token to downstream: {}", request.getURI());
        } else {
            log.warn("No OAuth2 token found in SecurityContext for request: {}",
                    request.getURI());
        }

        return execution.proceed(request, body);
    }
}
