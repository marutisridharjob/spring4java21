package com.example.processingservice.service;

import com.example.processingservice.dto.RequestDto;
import com.example.processingservice.dto.ResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessingService {

    private final RestClient backendRestClient;

    public ResponseDto process(RequestDto requestDto) {
        log.info("processing-service: forwarding to backend-service");

        ResponseDto backendResponse = backendRestClient
                .post()
                .uri("/api/v1/execute")
                .body(requestDto)
                .retrieve()
                .body(ResponseDto.class);

        log.info("Got response from backend-service: status={}",
                backendResponse != null ? backendResponse.status() : "null");

        return backendResponse;
    }
}
