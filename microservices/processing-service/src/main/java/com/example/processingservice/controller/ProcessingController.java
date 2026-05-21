package com.example.processingservice.controller;

import com.example.processingservice.dto.RequestDto;
import com.example.processingservice.dto.ResponseDto;
import com.example.processingservice.service.ProcessingService;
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
public class ProcessingController {

    private final ProcessingService processingService;

    @PostMapping("/process")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResponseDto> process(
            @Valid @RequestBody RequestDto requestDto,
            @AuthenticationPrincipal Jwt jwt) {

        log.info("processing-service received request from subject={}",
                jwt.getSubject());

        String username = jwt.getClaimAsString("preferred_username");
        log.debug("Propagated username: {}", username);

        ResponseDto response = processingService.process(requestDto);
        return ResponseEntity.ok(response);
    }
}
