package com.example.requestservice.controller;

import com.example.requestservice.dto.RequestDto;
import com.example.requestservice.dto.ResponseDto;
import com.example.requestservice.service.RequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class RequestController {

    private final RequestService requestService;

    @PostMapping("/request")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<ResponseDto> handleRequest(
            @Valid @RequestBody RequestDto requestDto,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("Received request from subject={} with field1={}",
                jwt.getSubject(), requestDto.field1());

        ResponseDto response = requestService.processRequest(requestDto);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/health-check")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<String> healthCheck(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok("request-service OK, user: " + jwt.getSubject());
    }
}
