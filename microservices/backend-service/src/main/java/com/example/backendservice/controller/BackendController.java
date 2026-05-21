package com.example.backendservice.controller;

import com.example.backendservice.dto.RequestDto;
import com.example.backendservice.dto.ResponseDto;
import com.example.backendservice.service.BackendService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class BackendController {

    private final BackendService backendService;

    @PostMapping("/execute")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResponseDto> execute(
            @Valid @RequestBody RequestDto requestDto,
            @AuthenticationPrincipal Jwt jwt) {

        // The JWT here is the same token originally issued to the end user
        // and relayed transparently through service1 -> service2 -> service3
        log.info("backend-service executing for subject={}, username={}",
                jwt.getSubject(),
                jwt.getClaimAsString("preferred_username"));

        JwtAuthenticationToken authToken =
                (JwtAuthenticationToken) SecurityContextHolder
                        .getContext().getAuthentication();
        log.debug("Authorities: {}", authToken.getAuthorities());

        ResponseDto response = backendService.execute(requestDto, jwt);
        return ResponseEntity.ok(response);
    }
}
