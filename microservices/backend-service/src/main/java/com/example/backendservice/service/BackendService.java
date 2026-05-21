package com.example.backendservice.service;

import com.example.backendservice.dto.RequestDto;
import com.example.backendservice.dto.ResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
public class BackendService {

    public ResponseDto execute(RequestDto requestDto, Jwt jwt) {
        log.info("backend-service: executing final logic for user={}",
                jwt.getSubject());

        // Terminal business logic — interact with databases, external APIs,
        // etc. using the verified end-user identity from the relayed JWT.
        Map<String, Object> result = Map.of(
                "field1", requestDto.field1(),
                "field2", requestDto.field2(),
                "field3", requestDto.field3(),
                "field4", requestDto.field4(),
                "executedBy", jwt.getSubject(),
                "username", String.valueOf(
                        jwt.getClaimAsString("preferred_username"))
        );

        return ResponseDto.ok(
                "Successfully executed by backend-service",
                "backend-service",
                result
        );
    }
}
