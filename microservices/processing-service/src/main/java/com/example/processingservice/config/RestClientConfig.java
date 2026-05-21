package com.example.processingservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Value("${services.backend.url}")
    private String backendServiceUrl;

    /**
     * RestClient for calling backend-service.
     * BearerTokenRelayInterceptor ensures the same JWT received
     * from request-service is forwarded to backend-service.
     */
    @Bean
    public RestClient backendRestClient() {
        return RestClient.builder()
                .baseUrl(backendServiceUrl)
                .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .requestInterceptor(new BearerTokenRelayInterceptor())
                .build();
    }
}
