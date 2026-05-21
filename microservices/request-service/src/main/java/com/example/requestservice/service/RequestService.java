package com.example.requestservice.service;

import com.example.requestservice.dto.RequestDto;
import com.example.requestservice.dto.ResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Slf4j
@Service
@RequiredArgsConstructor
public class RequestService {

    private final RestClient processingRestClient;

    public ResponseDto processRequest(RequestDto requestDto) {
        log.info("Forwarding to processing-service: field1={}", requestDto.field1());

        ResponseDto response = processingRestClient
                .post()
                .uri("/api/v1/process")
                .body(requestDto)
                .retrieve()
                .body(ResponseDto.class);

        log.info("Got response from processing-service: status={}",
                response != null ? response.status() : "null");

        return response;
    }
}
