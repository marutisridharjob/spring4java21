package com.example.processingservice.config;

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
 * Propagates the relayed JWT Bearer token further downstream
 * from processing-service to backend-service.
 *
 * The token was originally issued to the end user, validated by
 * request-service, and relayed here. This interceptor continues
 * that chain so the same user identity reaches backend-service.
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
            log.debug("Relaying Bearer token to backend: {}", request.getURI());
        } else {
            log.warn("No OAuth2 token in SecurityContext for: {}", request.getURI());
        }

        return execution.proceed(request, body);
    }
}
