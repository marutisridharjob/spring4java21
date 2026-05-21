package com.example.requestservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Value("${services.processing.url}")
    private String processingServiceUrl;

    /**
     * RestClient pre-configured with BearerTokenRelayInterceptor.
     * Every call made through this client will automatically carry
     * the caller's JWT token in the Authorization header.
     */
    @Bean
    public RestClient processingRestClient() {
        return RestClient.builder()
                .baseUrl(processingServiceUrl)
                .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .requestInterceptor(new BearerTokenRelayInterceptor())
                .build();
    }
}
